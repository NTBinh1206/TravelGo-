package com.travelgo.app.ui.explore

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.data.place.ClosedReportRepository
import com.travelgo.app.data.place.FoodPlaces
import com.travelgo.app.data.place.Place
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.di.AppContainer
import com.travelgo.app.ui.common.LoadState
import com.travelgo.app.ui.common.anchored
import com.travelgo.app.ui.common.loadFlow
import com.travelgo.app.ui.common.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOption(val label: String) { NEAREST("Gần nhất"), TOP_SCORE("Nổi bật") }

/** Chờ người dùng ngừng gõ bấy lâu (ms) rồi mới tìm quán. */
const val FOOD_SEARCH_DEBOUNCE_MS = 300L

/** Chip "Ăn uống" ở Khám phá: gồm cả quán ăn và quán nước. */
const val FOOD_GROUP = "an_uong"

/**
 * Màn khác muốn mở Khám phá ở sẵn một nhóm, ví dụ Trang chủ bấm "Xem tất cả" ở mục Ăn uống.
 * Khám phá là một tab nên không truyền tham số điều hướng được; ViewModel đọc yêu cầu này rồi xoá đi.
 */
object ExploreRequest {
    internal val category = MutableStateFlow<String?>(null)

    fun open(category: String) {
        this.category.value = category
    }
}

/** Lọc thêm khi đang xem Ăn uống. */
enum class FoodKind(val label: String, val category: String?) {
    ALL("Tất cả", null),
    QUAN_AN("Quán ăn", FoodPlaces.QUAN_AN),
    QUAN_NUOC("Cà phê, trà", FoodPlaces.QUAN_NUOC),
}

data class ExploreUiState(
    val me: GeoPoint = GeoPoint.DEFAULT,
    val category: String? = null,         // null = tất cả, FOOD_GROUP = ăn uống
    val sort: SortOption = SortOption.NEAREST,
    val foodKind: FoodKind = FoodKind.ALL,
    val places: LoadState<List<Place>> = LoadState.Loading, // đã lọc + sắp xếp
    val flaggedFood: Set<String> = emptySet(),            // quán gắn nhãn "có thể đã đóng cửa"
    val foodQuery: String = "",                            // chữ đang tìm quán (đã bỏ khoảng trắng hai đầu)
) {
    val isFood: Boolean get() = category == FOOD_GROUP
}

/** ViewModel màn 04 · Khám phá: lọc theo loại, sắp xếp gần nhất / nổi bật; riêng Ăn uống lấy quán quanh bạn. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModel(
    private val placeRepository: PlaceRepository = AppContainer.placeRepository,
    private val location: LocationProvider = AppContainer.locationProvider,
    private val closedReports: ClosedReportRepository = AppContainer.closedReports,
) : ViewModel() {

    private val category = MutableStateFlow<String?>(null)
    private val sort = MutableStateFlow(SortOption.NEAREST)
    private val foodKind = MutableStateFlow(FoodKind.ALL)
    private val retry = MutableStateFlow(0)

    /**
     * Chữ trong ô tìm quán. Dùng state của Compose để ô nhập cập nhật ngay, gõ tiếng Việt (Telex/VNI)
     * không nhảy con trỏ (giống SearchViewModel). [foodSearch] là bản đã bỏ khoảng trắng, dùng để tìm.
     */
    var foodQuery by mutableStateOf("")
        private set
    private val foodSearch = MutableStateFlow("")

    init {
        viewModelScope.launch {
            ExploreRequest.category.filterNotNull().collect { requested ->
                category.value = requested
                ExploreRequest.category.value = null
            }
        }
    }

    private val nearby = combine(location.currentLocation.anchored(), retry) { center, _ -> center }
        .flatMapLatest { center -> loadFlow { placeRepository.getNearbyPlaces(center) } }
        // Giữ kết quả suốt đời ViewModel: rời màn rồi quay lại không phải tải lại.
        .stateIn(viewModelScope, SharingStarted.Lazily, LoadState.Loading)

    // Quán ăn uống chỉ tải khi người dùng chọn chip "Ăn uống". Có chữ trong ô tìm quán thì tìm trên mọi quán trong 10 km.
    private val allFood = combine(
        location.currentLocation.anchored(),
        retry,
        category.map { it == FOOD_GROUP }.distinctUntilChanged(),
        foodSearch,
    ) { center, _, wanted, q -> Triple(center, wanted, q) }
        .flatMapLatest { (center, wanted, q) ->
            when {
                !wanted -> flowOf(LoadState.Loading)
                q.isEmpty() -> loadFlow {
                    placeRepository.getFoodPlaces(center).also {
                        // Chuẩn bị ngầm cho ô tìm quán trong lúc người dùng xem danh sách.
                        viewModelScope.launch { placeRepository.prepareFoodSearch(center) }
                    }
                }
                else -> loadFlow {
                    delay(FOOD_SEARCH_DEBOUNCE_MS) // gõ tiếp trong lúc chờ thì lần tìm này bị huỷ
                    placeRepository.searchFood(center, q)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, LoadState.Loading)

    // Bỏ quán mình đã báo đóng cửa; có người báo mới thì danh sách tự cập nhật.
    private val food = combine(allFood, closedReports.hiddenIds) { state, hidden ->
        state.map { list -> list.filterNot { it.id in hidden } }
    }

    private val source = combine(category, nearby, food, closedReports.flaggedIds, foodSearch) { cat, nearbyState, foodState, flagged, q ->
        Triple(if (cat == FOOD_GROUP) foodState else nearbyState, flagged, q)
    }

    val uiState: StateFlow<ExploreUiState> =
        combine(location.currentLocation, category, sort, foodKind, source) { current, cat, order, kind, (state, flagged, q) ->
            val me = current ?: GeoPoint.DEFAULT
            ExploreUiState(
                me = me,
                category = cat,
                sort = order,
                foodKind = kind,
                flaggedFood = flagged,
                foodQuery = q,
                places = state.map { list ->
                    if (cat == FOOD_GROUP) {
                        // Quán không có điểm đánh giá nên xếp theo khoảng cách; quán gắn nhãn "có thể đã
                        // đóng cửa" xếp cuối. Đang tìm quán thì giữ thứ tự của kết quả tìm (khớp trọn chữ trước).
                        list.filter { kind.category == null || it.category == kind.category }
                            .let { filtered ->
                                if (q.isEmpty()) filtered.sortedWith(compareBy({ it.id in flagged }, { me.distanceKmTo(it.location) }))
                                else filtered.sortedBy { it.id in flagged }
                            }
                    } else {
                        list.filter { cat == null || it.category == cat }.let { filtered ->
                            when (order) {
                                SortOption.NEAREST -> filtered.sortedBy { me.distanceKmTo(it.location) }
                                SortOption.TOP_SCORE -> filtered.sortedByDescending { it.score }
                            }
                        }
                    }
                },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreUiState())

    fun onFoodQueryChange(text: String) {
        foodQuery = text
        foodSearch.value = text.trim()
    }

    fun selectCategory(key: String?) {
        category.value = key
    }

    fun selectSort(option: SortOption) {
        sort.value = option
    }

    fun selectFoodKind(kind: FoodKind) {
        foodKind.value = kind
    }

    fun retry() {
        retry.value++
    }
}
