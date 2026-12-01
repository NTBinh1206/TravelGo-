package com.travelgo.app.ui.auth

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.travelgo.app.data.location.LocationOption
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.location.Town
import com.travelgo.app.data.location.searchLocations
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.di.AppContainer
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel màn Chọn vị trí (Người 1): tìm không dấu trong 34 tỉnh thành, tên tỉnh cũ
 * và thành phố, thị xã của bộ dữ liệu (gõ "phan thiet" ra Phan Thiết), rồi lưu nơi được chọn.
 * Phần xin quyền + bật GPS dùng hộp thoại của hệ thống nên nằm ở màn hình (rememberGpsLocator).
 */
class LocationPickerViewModel(
    private val location: LocationProvider = AppContainer.locationProvider,
    private val places: PlaceRepository = AppContainer.placeRepository,
) : ViewModel() {

    /** Chữ trong ô tìm kiếm (state của Compose để gõ tiếng Việt không bị giật). */
    var query by mutableStateOf("")
        private set

    /** Thành phố, thị xã đọc từ bộ dữ liệu ở nền. Chưa đọc xong thì vẫn tìm được 34 tỉnh thành. */
    private var towns by mutableStateOf<List<Town>>(emptyList())

    /** Kết quả theo [query]: tỉnh thành, tỉnh cũ, rồi thành phố, thị xã. Ô trống thì là 34 tỉnh thành. */
    val options: List<LocationOption> by derivedStateOf { searchLocations(query, towns) }

    /** Tên vị trí đang chọn, để đánh dấu trong danh sách. */
    val currentName: StateFlow<String?> = location.placeName

    init {
        viewModelScope.launch {
            towns = runCatching { places.getTowns() }.getOrDefault(emptyList())
        }
    }

    fun onQueryChange(text: String) {
        query = text
    }

    fun pick(option: LocationOption) {
        location.updateLocation(option.center, option.name)
    }
}
