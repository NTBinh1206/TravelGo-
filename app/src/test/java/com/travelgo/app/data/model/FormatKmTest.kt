package com.travelgo.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** Cách hiện khoảng cách trên thẻ, màn Chi tiết và màn Lộ trình. */
class FormatKmTest {
    @Test fun veryClose_isNotZeroKm() {
        assertEquals("Dưới 100 m", formatKm(0.0))
        assertEquals("Dưới 100 m", formatKm(0.04))
    }

    @Test fun normalDistances() {
        assertEquals("0,1 km", formatKm(0.1))
        assertEquals("2,1 km", formatKm(2.1))
        assertEquals("24 km", formatKm(24.3))
    }
}
