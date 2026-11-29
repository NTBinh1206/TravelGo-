package com.travelgo.app.data.location

import com.travelgo.app.data.model.GeoPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * QUY ƯỚC CHUNG: vị trí hiện tại của người dùng. Người 1 cung cấp.
 *
 * Cách dùng ở màn khác (Người 2, Người 3):
 *   val me by AppContainer.locationProvider.currentLocation.collectAsState()
 *   val center = me ?: GeoPoint.DEFAULT
 *
 * - currentLocation: toạ độ, null nghĩa là chưa có vị trí (chưa cho quyền / chưa chọn).
 * - placeName: tên ngắn để hiển thị, ví dụ "Đà Nẵng".
 * - isManual: true khi vị trí do người dùng tự chọn (tỉnh thành, điểm đến nổi bật), không phải GPS.
 */
interface LocationProvider {
    val currentLocation: StateFlow<GeoPoint?>
    val placeName: StateFlow<String?>

    /**
     * Vị trí đang dùng là do người dùng tự chọn. Khi đó mở lại app KHÔNG lấy GPS ghi đè,
     * chỉ đổi khi người dùng bấm "Dùng vị trí hiện tại" (gọi [refreshFromGps]).
     */
    val isManual: StateFlow<Boolean>

    /** Đặt vị trí bằng tay (ví dụ người dùng chọn tỉnh thành). Sau đó [isManual] = true. */
    fun updateLocation(point: GeoPoint, placeName: String? = null)

    /** Đã được cấp quyền vị trí chưa. */
    fun hasPermission(): Boolean

    /** Lấy vị trí GPS hiện tại và dùng nó (sau đó [isManual] = false). Chỉ gọi khi đã có quyền. */
    suspend fun refreshFromGps(): Result<GeoPoint>

    /**
     * Đọc GPS ngay lúc này mà KHÔNG đổi vị trí đã lưu (người dùng có thể đang xem một tỉnh khác).
     * Dùng để kiểm tra người dùng có thật sự đứng gần quán trước khi báo quán đóng cửa.
     */
    suspend fun freshFix(): Result<GpsFix> = Result.failure(LocationUnavailableException())
}

/**
 * Mở app có nên tự cập nhật GPS ngầm không: chỉ khi đã có quyền và người dùng không tự chọn vị trí khác
 * (đang xem Đà Nẵng thì mở lại app vẫn là Đà Nẵng).
 */
fun LocationProvider.shouldRefreshOnStart(): Boolean = !isManual.value && hasPermission()

/** Một lần đọc GPS. [mock] = true khi Android báo đây là vị trí giả (do app giả lập vị trí tạo ra). */
data class GpsFix(val point: GeoPoint, val mock: Boolean = false)

/** Không lấy được vị trí (GPS tắt, máy ảo chưa đặt vị trí, hết thời gian chờ…). */
class LocationUnavailableException : Exception("Không lấy được vị trí hiện tại")

/** Bản giả, giữ vị trí trong bộ nhớ. Dùng cho test hoặc Preview. */
class InMemoryLocationProvider : LocationProvider {
    private val _currentLocation = MutableStateFlow<GeoPoint?>(null)
    private val _placeName = MutableStateFlow<String?>(null)
    private val _isManual = MutableStateFlow(false)
    override val currentLocation: StateFlow<GeoPoint?> = _currentLocation.asStateFlow()
    override val placeName: StateFlow<String?> = _placeName.asStateFlow()
    override val isManual: StateFlow<Boolean> = _isManual.asStateFlow()

    override fun updateLocation(point: GeoPoint, placeName: String?) {
        _currentLocation.value = point
        _placeName.value = placeName
        _isManual.value = true
    }

    /** Giả lập đã cấp quyền vị trí. */
    var permission: Boolean = false

    override fun hasPermission(): Boolean = permission

    /** Toạ độ GPS trả về cho [refreshFromGps]; null nghĩa là không lấy được vị trí. */
    var gpsPoint: GeoPoint? = null

    override suspend fun refreshFromGps(): Result<GeoPoint> {
        val point = gpsPoint ?: return Result.failure(LocationUnavailableException())
        _currentLocation.value = point
        _placeName.value = "Vị trí của bạn"
        _isManual.value = false
        return Result.success(point)
    }

    /** Kết quả GPS trả về cho [freshFix]; null nghĩa là không lấy được vị trí. */
    var fix: GpsFix? = null

    override suspend fun freshFix(): Result<GpsFix> =
        fix?.let { Result.success(it) } ?: Result.failure(LocationUnavailableException())
}
