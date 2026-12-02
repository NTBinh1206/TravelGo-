package com.travelgo.app.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.travelgo.app.data.location.LocationOption
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.location.Town
import com.travelgo.app.data.location.searchLocations
import com.travelgo.app.data.location.withCurrentFirst
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /**
     * Kết quả theo [query]: tỉnh thành, tỉnh cũ, rồi thành phố, thị xã. Ô trống thì là 34 tỉnh thành.
     * Tính ở luồng nền (Dispatchers.Default) mỗi khi gõ, để giao diện không bị khựng (lỗi ANR trên máy ảo).
     */
    var options by mutableStateOf(searchLocations("", emptyList()))
        private set

    /** Tên vị trí đang chọn, để đánh dấu trong danh sách. */
    val currentName: StateFlow<String?> = location.placeName

    /** Danh sách hiện ra: như [options], ô trống thì thêm vị trí đang chọn lên đầu nếu nó không phải tỉnh thành. */
    fun shownOptions(name: String?): List<LocationOption> =
        withCurrentFirst(options, query, name, location.currentLocation.value)

    init {
        viewModelScope.launch {
            towns = runCatching { places.getTowns() }.getOrDefault(emptyList())
        }
        viewModelScope.launch {
            // Gõ nhanh thì bỏ lượt tính cũ, chỉ lấy kết quả của chữ mới nhất.
            snapshotFlow { query to towns }.collectLatest { (q, t) ->
                options = withContext(Dispatchers.Default) { searchLocations(q, t) }
            }
        }
    }

    fun onQueryChange(text: String) {
        query = text
    }

    fun pick(option: LocationOption) {
        location.updateLocation(option.center, option.name)
    }
}
