package com.travelgo.app.ui.explore

import android.util.Log
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.travelgo.app.data.location.InMemoryLocationProvider
import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.data.place.FoodSearch
import com.travelgo.app.data.place.InMemoryClosedReports
import com.travelgo.app.data.place.OsmPlaceRepository
import com.travelgo.app.data.place.Place
import com.travelgo.app.di.AppContainer
import com.travelgo.app.ui.common.LoadState
import com.travelgo.app.ui.theme.TravelGoTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Chạy trên máy ảo / điện thoại: mở Khám phá → Ăn uống với dữ liệu quán thật (assets/food_vn.tsv) ở TP.HCM,
 * gõ chữ vào ô tìm quán như người dùng và kiểm tra danh sách. Đo luôn thời gian để bắt lỗi app đứng.
 */
@RunWith(AndroidJUnit4::class)
class FoodSearchUiTest {

    @get:Rule val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val hcm = GeoPoint(10.7769, 106.7009)
    private lateinit var vm: ExploreViewModel

    /** Mở màn Khám phá với vị trí [at]. */
    private fun open(at: GeoPoint, name: String) {
        AppContainer.init(context)
        val location = InMemoryLocationProvider().apply { updateLocation(at, name) }
        vm = ExploreViewModel(
            placeRepository = OsmPlaceRepository(context, location),
            location = location,
            closedReports = InMemoryClosedReports(myUid = "ui-test"),
        )
        rule.setContent {
            TravelGoTheme { ExploreScreen(onOpenSearch = {}, onChangeLocation = {}, onOpenPlace = {}, viewModel = vm) }
        }
    }

    /**
     * Chờ tới khi đang xem Ăn uống, chữ tìm là [query] và danh sách đã tải xong thoả [ok]
     * (tránh đọc nhầm danh sách cũ của lần gõ trước). Trả về số mili giây đã chờ.
     */
    private fun waitForResult(query: String, ok: (List<Place>) -> Boolean): Long {
        val start = System.currentTimeMillis()
        try {
            rule.waitUntil(TIMEOUT_MS) {
                val s = vm.uiState.value
                val list = (s.places as? LoadState.Ready)?.data
                s.isFood && s.foodQuery == query && list != null && ok(list)
            }
        } catch (e: Throwable) {
            val s = vm.uiState.value
            val list = (s.places as? LoadState.Ready)?.data
            throw AssertionError(
                "Chờ \"$query\" quá ${TIMEOUT_MS / 1000} giây. Lúc đó: isFood=${s.isFood}, foodQuery=\"${s.foodQuery}\", " +
                    "ô nhập=\"${vm.foodQuery}\", " +
                    "places=${s.places::class.simpleName}, ${list?.size} quán: ${list?.take(4)?.map { it.name }}",
                e,
            )
        }
        rule.waitForIdle()
        return System.currentTimeMillis() - start
    }

    private fun shown(): List<Place> = (vm.uiState.value.places as LoadState.Ready).data

    /** Dừng một chút để người xem kịp thấy kết quả trên màn hình máy ảo. */
    private fun pause() = Thread.sleep(1_500)

    @Test fun outskirts_noShopWithin2Km_stillShowsShopsWithin10Km() {
        // Xã Đông Thạnh (Hóc Môn): OpenStreetMap không có quán nào trong 2 km, quán gần nhất cách khoảng 2,5 km.
        val dongThanh = GeoPoint(10.90221, 106.63652)
        open(dongThanh, "Xã Đông Thạnh")
        rule.onNodeWithText("Ăn uống").performClick()
        val ms = waitForResult("") { it.isNotEmpty() }
        val list = shown()
        val km = list.map { dongThanh.distanceKmTo(it.location) }
        Log.d(TAG, "Đông Thạnh: ${list.size} quán sau $ms ms, gần nhất ${km.first()} km: ${list.take(3).map { it.name }}")
        assertTrue("Phải có quán (có ${list.size})", list.size >= 10)
        assertTrue("Quán gần nhất cách khoảng 2,5 km (là ${km.first()})", km.first() in 2.0..3.0)
        assertTrue("Mọi quán trong 10 km", km.all { it <= 10.0 })
        assertTrue("Xếp gần trước", km.zipWithNext().all { (a, b) -> a <= b })
        assertTrue("Tải quán không được làm app đứng (mất $ms ms)", ms < MAX_WAIT_MS)
        pause()
    }

    @Test fun typeDish_listShowsOnlyMatchingShops_thenClear() {
        open(hcm, "TP. Hồ Chí Minh")
        rule.onNodeWithText("Ăn uống").performClick()
        waitForResult("") { it.isNotEmpty() }
        val all = shown()
        rule.onNodeWithText("${all.size} quán").assertExists()
        // Người dùng xem danh sách vài giây rồi mới bấm ô tìm; trong lúc đó app chuẩn bị ngầm cho việc tìm quán.
        Thread.sleep(USER_LOOKS_MS)

        // Gõ có dấu: chỉ ra quán có chữ "phở"
        val box = rule.onNode(hasSetTextAction())
        box.performTextInput("phở")
        val phoMs = waitForResult("phở") { list -> list.isNotEmpty() && list.all { "phở" in "${it.name} ${it.tagline}".lowercase() } }
        val pho = shown()
        Log.d(TAG, "phở: ${pho.size} quán sau $phoMs ms: ${pho.take(5).map { it.name }}")
        assertTrue("Tìm quán không được làm app đứng (mất $phoMs ms)", phoMs < MAX_WAIT_MS)
        rule.onNodeWithText("${pho.size} quán khớp").assertExists()
        pause()

        // Gõ không dấu: "ca phe" ra quán cà phê
        box.performTextClearance()
        box.performTextInput("ca phe")
        val cafeMs = waitForResult("ca phe") { list -> list.isNotEmpty() && list.all { FoodSearch.matchLevel(it, "ca phe") > 0 } }
        val cafe = shown()
        Log.d(TAG, "ca phe: ${cafe.size} quán sau $cafeMs ms: ${cafe.take(5).map { it.name }}")
        assertTrue("Tìm quán không được làm app đứng (mất $cafeMs ms)", cafeMs < MAX_WAIT_MS)
        pause()

        // Chữ vô nghĩa: báo không có quán, bấm "Xoá chữ tìm" thì hiện lại đủ quán
        box.performTextClearance()
        box.performTextInput("zzzz")
        waitForResult("zzzz") { it.isEmpty() }
        rule.onNodeWithText("Không có quán nào khớp", substring = true).assertExists()
        pause()
        rule.onNodeWithText("Xoá chữ tìm").performClick()
        waitForResult("") { it.size == all.size }
        rule.onNodeWithText("${all.size} quán").assertExists()
        pause()
    }

    private companion object {
        const val TAG = "FoodSearchUiTest"
        const val TIMEOUT_MS = 20_000L
        const val MAX_WAIT_MS = 5_000L
        const val USER_LOOKS_MS = 3_000L
    }
}
