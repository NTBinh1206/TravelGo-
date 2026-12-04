package com.travelgo.app.ui.place

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.data.place.Place
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.data.route.RoadRouter
import com.travelgo.app.di.AppContainer
import com.travelgo.app.domain.route.TravelTable
import com.travelgo.app.ui.common.LoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Trạng thái màn Chi tiết địa điểm. */
data class PlaceDetailUiState(
    /** Đang tải / lỗi / đã có điểm. Không tìm thấy điểm theo id cũng tính là lỗi. */
    val place: LoadState<Place> = LoadState.Loading,
    /** Khoảng cách từ vị trí hiện tại (null nếu chưa biết vị trí). Xem [distanceByRoad]. */
    val distanceKm: Double? = null,
    /**
     * true: [distanceKm] là quãng đường đi thật theo đường bộ (OSRM), gần với số của Google Maps.
     * false: tạm dùng đường chim bay (đang hỏi OSRM, hoặc mất mạng), ngắn hơn đường đi thật.
     */
    val distanceByRoad: Boolean = false,
    /** Vị trí app đang dùng, làm điểm xuất phát khi bấm "Chỉ đường". */
    val myLocation: GeoPoint? = null,
    /** Đoạn giới thiệu Wikipedia; null khi chưa tải xong hoặc điểm không có bài Wikipedia. */
    val description: String? = null,
    /** Đang hỏi Wikipedia (hiện dòng "Đang tải giới thiệu…"). */
    val loadingDescription: Boolean = false,
)

/**
 * ViewModel màn Chi tiết địa điểm (Người 2).
 * Lấy điểm theo [placeId] từ repository (điểm đã hiện ở danh sách nên có sẵn, không cần mạng),
 * rồi hỏi thêm Wikipedia ảnh + đoạn giới thiệu (cần mạng, lỗi thì vẫn hiện phần còn lại).
 * Khoảng cách: hiện ngay số đường chim bay, rồi hỏi OSRM quãng đường đi thật để khớp với Google Maps.
 */
class PlaceDetailViewModel(
    private val placeId: String,
    private val placeRepository: PlaceRepository = AppContainer.placeRepository,
    location: LocationProvider = AppContainer.locationProvider,
    private val roadRouter: RoadRouter = AppContainer.roadRouter,
) : ViewModel() {

    private val state = MutableStateFlow(PlaceDetailUiState())

    /** Quãng đường bộ OSRM trả về cho điểm đang xem; null khi chưa có (đang hỏi hoặc lỗi mạng). */
    private val road = MutableStateFlow<RoadDistance?>(null)

    val uiState: StateFlow<PlaceDetailUiState> =
        combine(state, location.currentLocation, road) { s, me, r ->
            val place = (s.place as? LoadState.Ready)?.data
            val byRoad = r?.takeIf { place != null && it.placeId == place.id }
            s.copy(
                distanceKm = byRoad?.km
                    ?: if (place != null && me != null) me.distanceKmTo(place.location) else null,
                distanceByRoad = byRoad != null,
                myLocation = me,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaceDetailUiState())

    init {
        load()
        watchRoadDistance(location)
    }

    fun retry() = load()

    private fun load() {
        viewModelScope.launch {
            state.update { it.copy(place = LoadState.Loading) }
            val place = try {
                placeRepository.getPlacesByIds(listOf(placeId)).firstOrNull()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (place == null) {
                state.update { it.copy(place = LoadState.Error) }
                return@launch
            }
            state.update { it.copy(place = LoadState.Ready(place), loadingDescription = true) }

            val wiki = try {
                placeRepository.getWikiInfo(placeId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val wikiImage = wiki?.imageUrl.orEmpty()
            state.update { current ->
                val shown = (current.place as? LoadState.Ready)?.data ?: place
                current.copy(
                    // Thẻ ở danh sách chưa kịp có ảnh thì lấy ảnh Wikipedia vừa tải.
                    place = LoadState.Ready(
                        if (shown.imageUrl.isBlank() && wikiImage.isNotBlank()) shown.copy(imageUrl = wikiImage) else shown,
                    ),
                    description = wiki?.description?.takeIf { it.isNotBlank() },
                    loadingDescription = false,
                )
            }
        }
    }

    /**
     * Hỏi OSRM quãng đường đi thật từ vị trí người dùng tới điểm đang xem.
     * GPS nhích dưới [ROAD_REFRESH_KM] thì không hỏi lại, tránh gửi dồn yêu cầu lên máy chủ OSRM công cộng.
     * Lỗi mạng thì giữ số đường chim bay (màn hình hiện kèm dấu "~").
     */
    private fun watchRoadDistance(location: LocationProvider) {
        viewModelScope.launch {
            combine(
                state.map { (it.place as? LoadState.Ready)?.data }
                    .filterNotNull()
                    .distinctUntilChangedBy { it.id },
                location.currentLocation.filterNotNull(),
            ) { place, me -> place to me }
                .distinctUntilChanged { old, new ->
                    old.first.id == new.first.id && old.second.distanceKmTo(new.second) < ROAD_REFRESH_KM
                }
                .collectLatest { (place, me) ->
                    val table = try {
                        roadRouter.table(me, listOf(place))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    val km = table?.takeIf { it.byRoad }?.let { t ->
                        val from = t.indexOf(TravelTable.START)
                        val to = t.indexOf(place.id)
                        if (from >= 0 && to >= 0) t.km[from][to] else null
                    }
                    if (km != null && km.isFinite() && km > 0) road.value = RoadDistance(place.id, km)
                }
        }
    }

    private data class RoadDistance(val placeId: String, val km: Double)

    private companion object {
        /** Đi xa hơn 200 m so với lần hỏi trước thì mới hỏi OSRM lại. */
        const val ROAD_REFRESH_KM = 0.2
    }
}
