package com.travelgo.app.ui.home

import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.ui.common.loadErrorText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Thẻ "Bạn đang ở ngoài Việt Nam" và câu báo lỗi theo tình trạng mạng. */
class HomeOutsideVietnamTest {

    @Test fun californiaEmulator_showsOutsideCard() {
        assertTrue(HomeUiState(me = GeoPoint(37.4220, -122.0841)).outsideVietnam)
    }

    @Test fun daNang_orUnknownLocation_noCard() {
        assertFalse(HomeUiState(me = GeoPoint(16.0544, 108.2022)).outsideVietnam)
        assertFalse(HomeUiState(me = null).outsideVietnam)
    }

    @Test fun errorText_dependsOnNetwork() {
        assertEquals("Không có kết nối mạng", loadErrorText(online = false).first)
        assertEquals("Máy chủ đang bận", loadErrorText(online = true).first)
    }
}
