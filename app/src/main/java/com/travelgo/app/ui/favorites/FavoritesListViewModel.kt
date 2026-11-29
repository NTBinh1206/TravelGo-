package com.travelgo.app.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.data.place.FavoriteRepository
import com.travelgo.app.data.place.Place
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.di.AppContainer
import com.travelgo.app.ui.common.LoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/** Trạng thái màn Địa điểm yêu thích. */
data class FavoritesListUiState(
    /** Các điểm đã thả tim, mới thả tim đứng đầu. */
    val places: LoadState<List<Place>> = LoadState.Loading,
    /** Số điểm đã thả tim nhưng chưa tải lại được thông tin (mất mạng, dữ liệu OSM đã đổi). */
    val missing: Int = 0,
    val me: GeoPoint? = null,
)

/**
 * ViewModel màn Địa điểm yêu thích (mở từ tab Cá nhân).
 * Lấy id từ [FavoriteRepository] rồi hỏi [PlaceRepository] thông tin từng điểm (có sẵn trong bộ dữ liệu
 * nên phần lớn không cần mạng). Bỏ tim ở đâu thì danh sách tự cập nhật, không hiện lại vòng xoay.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesListViewModel(
    private val favorites: FavoriteRepository = AppContainer.favorites,
    private val placeRepository: PlaceRepository = AppContainer.placeRepository,
    location: LocationProvider = AppContainer.locationProvider,
) : ViewModel() {

    private val retry = MutableStateFlow(0)

    private val loaded = combine(favorites.favoriteIds, retry) { ids, _ -> ids.toList() }
        .mapLatest { ids -> load(ids) }

    val uiState: StateFlow<FavoritesListUiState> =
        combine(loaded, location.currentLocation) { (places, missing), me ->
            FavoritesListUiState(places = places, missing = missing, me = me)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesListUiState())

    fun retry() {
        retry.value++
    }

    /** Bỏ tim ngay trên danh sách; lỗi thì [onError] nhận câu báo. */
    fun remove(place: Place, onError: (String) -> Unit) {
        favorites.setFavorite(place, liked = false) { onError("Chưa bỏ được yêu thích, thử lại sau") }
    }

    private suspend fun load(ids: List<String>): Pair<LoadState<List<Place>>, Int> {
        if (ids.isEmpty()) return LoadState.Ready(emptyList<Place>()) to 0
        return try {
            val found = placeRepository.getPlacesByIds(ids)
            val missing = ids.size - found.size
            // Không tải được điểm nào (thường do mất mạng) thì hiện lỗi để người dùng bấm "Thử lại".
            if (found.isEmpty()) LoadState.Error to missing else LoadState.Ready(found) to missing
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadState.Error to ids.size
        }
    }
}
