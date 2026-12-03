package com.travelgo.app

import android.util.Log
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Kiểm thử toàn app trên máy ảo / điện thoại thật, đi như người dùng trước buổi báo cáo:
 * vào app, gõ tìm thành phố, đổi sang TP.HCM, qua mọi chip Khám phá, tìm kiếm, chi tiết, lộ trình 3 chế độ,
 * xoay màn hình, TẮT MẠNG (chế độ máy bay) xem lộ trình tự ước lượng, hộp thoại đăng xuất. Mỗi bước có giới hạn
 * thời gian để bắt lỗi app đứng.
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeUiTest {

    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun has(text: String, substring: Boolean = false) =
        rule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** Chờ có chữ [text] trên màn hình, quá [timeoutMs] thì báo lỗi rõ bước nào. Trả về số ms đã chờ. */
    private fun waitText(step: String, text: String, timeoutMs: Long, substring: Boolean = false): Long {
        val t0 = System.currentTimeMillis()
        try {
            rule.waitUntil(timeoutMs) { has(text, substring) }
        } catch (e: Throwable) {
            throw AssertionError("[$step] Sau ${timeoutMs / 1000} giây vẫn chưa thấy \"$text\". Màn hình đang có: ${screenTexts()}", e)
        }
        rule.waitForIdle()
        val ms = System.currentTimeMillis() - t0
        Log.d(TAG, "[$step] $ms ms")
        return ms
    }

    /** Các chữ đang hiện trên màn hình, để khi test lỗi biết app đang ở đâu. */
    private fun screenTexts(): String = runCatching {
        rule.onAllNodes(isRoot()).fetchSemanticsNodes().flatMap { root ->
            fun walk(n: SemanticsNode): List<String> =
                (n.config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList()) + n.children.flatMap(::walk)
            walk(root)
        }.distinct().take(40).joinToString(" | ")
    }.getOrDefault("(không đọc được)")

    private fun node(text: String, substring: Boolean = false): SemanticsNodeInteraction =
        rule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).onFirst()

    private fun shell(cmd: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        BufferedReader(InputStreamReader(android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd))).use { it.readText() }
    }

    /** Vào tới Trang chủ dù máy đang ở màn Đăng nhập hay màn xin quyền vị trí. */
    private fun reachHome() {
        rule.waitUntil(30_000) {
            has("Điểm đến nổi bật") || has("Dùng thử không cần tài khoản") || has("Để sau") || has("Tìm tỉnh, thành phố, thị xã")
        }
        if (has("Dùng thử không cần tài khoản")) {
            node("Dùng thử không cần tài khoản").performClick()
            rule.waitUntil(20_000) { has("Để sau") || has("Điểm đến nổi bật") }
        }
        if (has("Để sau")) node("Để sau").performClick()
        if (has("Tìm tỉnh, thành phố, thị xã")) {
            waitText("chọn vị trí lần đầu", "Đà Nẵng", 10_000)
            node("Đà Nẵng").performClick()
        }
        waitText("vào Trang chủ", "Điểm đến nổi bật", 20_000)
    }

    private fun openPicker() {
        node(if (has("Đang xem")) "Đang xem" else "Vị trí hiện tại").performClick()
        waitText("mở Chọn vị trí", "Tìm tỉnh, thành phố, thị xã", 10_000)
    }

    @Test fun fullUserJourney_noFreeze_noCrash_offlineFallback() {
        reachHome()

        // 1. Chọn vị trí: gõ tên thành phố (lỗi ANR cũ), kết quả phải ra nhanh.
        openPicker()
        rule.onNode(hasSetTextAction()).performTextInput("phan thiet")
        // Ngay sau khi mở app, danh sách thành phố còn đang đọc ở nền (cùng lúc Trang chủ tải dữ liệu),
        // trên máy ảo mất 2–4 giây. Lỗi ANR cũ là app đứng hẳn trên 10 giây, nên đặt ngưỡng 6 giây.
        val typeMs = waitText("gõ phan thiet", "Phan Thiết", 8_000)
        assertTrue("Gõ tìm thành phố quá chậm: $typeMs ms", typeMs < 6_000)
        node("Phan Thiết").performClick()
        waitText("về Trang chủ Phan Thiết", "Phan Thiết", 10_000)
        waitText("Trang chủ Phan Thiết có Điểm nổi bật", "Điểm đến nổi bật", 10_000)

        // 2. Đổi sang TP.HCM (lỗi app đứng 10 giây cũ): Trang chủ phải hiện lại nhanh.
        openPicker()
        waitText("danh sách tỉnh", "TP. Hồ Chí Minh", 5_000)
        val t0 = System.currentTimeMillis()
        node("TP. Hồ Chí Minh").performClick()
        waitText("Trang chủ TP.HCM", "Điểm đến nổi bật", 10_000)
        rule.waitForIdle()
        val hcmMs = System.currentTimeMillis() - t0
        Log.d(TAG, "Đổi sang TP.HCM: $hcmMs ms")
        assertTrue("Đổi sang TP.HCM mất $hcmMs ms (app đứng?)", hcmMs < 5_000)

        // 3. Khám phá: bấm qua mọi chip.
        rule.onAllNodesWithText("Khám phá", useUnmergedTree = true).onLast().performClick()
        waitText("mở Khám phá", "Tất cả", 10_000)
        for (chip in listOf("Biển", "Núi", "Thành phố", "Văn hóa", "Thiên nhiên", "Ăn uống", "Tất cả")) {
            node(chip).performClick()
            val ms = System.currentTimeMillis()
            rule.waitUntil(15_000) { has(" quán", substring = true) || has(" địa điểm", substring = true) || has("Chưa", substring = true) || has("Không", substring = true) }
            rule.waitForIdle()
            Log.d(TAG, "chip $chip: ${System.currentTimeMillis() - ms} ms")
        }

        // 4. Tìm kiếm "da lat" rồi mở chi tiết Đà Lạt.
        rule.onAllNodesWithText("Trang chủ", useUnmergedTree = true).onLast().performClick()
        waitText("về Trang chủ", "Bạn muốn đi đâu?", 10_000)
        node("Bạn muốn đi đâu?").performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasSetTextAction()).performTextInput("da lat")
        waitText("kết quả tìm da lat", "kết quả", 15_000, substring = true)
        waitText("có Đà Lạt", "Đà Lạt", 15_000, substring = true)
        Espresso.closeSoftKeyboard()
        // Bấm thẻ kết quả đầu tiên (bấm thẻ cuối có thể trúng thanh điều hướng dưới đáy).
        rule.onAllNodes(hasText("Đà Lạt", substring = true) and hasClickAction()).onFirst().performClick()
        waitText("chi tiết", "Giới thiệu", 15_000)
        Espresso.pressBack()
        Espresso.pressBack()
        waitText("về Trang chủ lần 2", "Bạn muốn đi đâu?", 10_000)

        // 5. Gần bạn → Lộ trình (có mạng): 3 chế độ, xoay màn hình.
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Gần bạn"))
        // Ba mục đều có nút "Xem tất cả": lấy nút nằm cùng hàng với tiêu đề "Gần bạn".
        rule.waitForIdle()
        val nearTop = rule.onAllNodes(hasText("Gần bạn")).fetchSemanticsNodes().first().boundsInRoot.center.y
        val seeAll = rule.onAllNodes(hasText("Xem tất cả")).fetchSemanticsNodes()
            .minByOrNull { kotlin.math.abs(it.boundsInRoot.center.y - nearTop) }!!
        rule.onNode(SemanticsMatcher("nút Xem tất cả của Gần bạn") { it.id == seeAll.id }).performClick()
        waitText("màn Gần bạn", "Lên lộ trình thông minh", 15_000, substring = true)
        node("Lên lộ trình thông minh", substring = true).performClick()
        val routeMs = waitText("lộ trình có mạng", "Quãng đường đo theo đường bộ", 25_000, substring = true)
        Log.d(TAG, "Lộ trình theo đường bộ sau $routeMs ms")
        for (mode in listOf("Ưu tiên điểm hay", "Khứ hồi", "Ngắn nhất")) {
            node(mode).performClick()
            waitText("chế độ $mode", "Quãng đường", 10_000)
        }
        rule.activityRule.scenario.recreate() // như xoay màn hình
        waitText("sau khi xoay vẫn còn lộ trình", "Quãng đường", 15_000)

        // 6. TẮT MẠNG: mở lại lộ trình, phải tự chuyển sang ước lượng chứ không treo.
        try {
            shell("cmd connectivity airplane-mode enable")
            Thread.sleep(3_000)
            Espresso.pressBack()
            waitText("về Gần bạn khi mất mạng", "Lên lộ trình thông minh", 15_000, substring = true)
            // Cùng 5 điểm thì app dùng lại số đường bộ đã tải (đúng, không cần mạng). Bỏ chọn 1 điểm để
            // app phải hỏi máy chủ cho bộ điểm mới, lúc này mất mạng nên phải tự chuyển sang ước lượng.
            rule.onAllNodes(hasContentDescription("Đã chọn") and hasClickAction()).onFirst().performClick()
            waitText("bỏ chọn còn 4 điểm", "(4 điểm)", 5_000, substring = true)
            node("Lên lộ trình thông minh", substring = true).performClick()
            val offMs = waitText("lộ trình khi mất mạng", "đang là ước lượng", 40_000, substring = true)
            Log.d(TAG, "Mất mạng: lộ trình ước lượng sau $offMs ms")
            assertTrue(has("Quãng đường"))
        } finally {
            shell("cmd connectivity airplane-mode disable")
        }
        Thread.sleep(3_000)
        Espresso.pressBack()
        Espresso.pressBack()

        // 7. Cá nhân: Đăng xuất phải hỏi lại, bấm Huỷ thì không đăng xuất.
        waitText("về Trang chủ lần 3", "Cá nhân", 10_000)
        rule.onAllNodesWithText("Cá nhân", useUnmergedTree = true).onLast().performClick()
        waitText("màn Cá nhân", "Đăng xuất", 10_000)
        node("Đăng xuất").performClick()
        waitText("hộp thoại đăng xuất", "Huỷ", 5_000)
        node("Huỷ").performClick()
        rule.waitForIdle()
        assertTrue("Bấm Huỷ mà vẫn bị đăng xuất", has("Đăng xuất") && !has("Dùng thử không cần tài khoản"))

        // Trả vị trí về Đà Nẵng như trước khi test.
        rule.onAllNodesWithText("Trang chủ", useUnmergedTree = true).onLast().performClick()
        waitText("về Trang chủ cuối", "Bạn muốn đi đâu?", 10_000)
        openPicker()
        node("Đà Nẵng").performClick()
        waitText("trả về Đà Nẵng", "Đà Nẵng", 10_000)
    }

    private companion object {
        const val TAG = "AppSmokeUiTest"
    }
}
