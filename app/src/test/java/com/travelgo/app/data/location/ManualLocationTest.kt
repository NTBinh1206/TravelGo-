package com.travelgo.app.data.location

import com.travelgo.app.data.model.GeoPoint
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mở lại app không lấy GPS ghi đè thành phố người dùng tự chọn. */
class ManualLocationTest {

    private val daNang = GeoPoint(16.0544, 108.2022)
    private val hcm = GeoPoint(10.7769, 106.7009)

    @Test fun pickedCity_isManual_andNotRefreshedOnStart() {
        val location = InMemoryLocationProvider().apply { permission = true }
        location.updateLocation(daNang, "Đà Nẵng")

        assertTrue(location.isManual.value)
        assertFalse(location.shouldRefreshOnStart())
    }

    @Test fun gpsLocation_refreshedOnStart() = runTest {
        val location = InMemoryLocationProvider().apply { permission = true; gpsPoint = hcm }
        location.refreshFromGps()

        assertFalse(location.isManual.value)
        assertTrue(location.shouldRefreshOnStart())
    }

    @Test fun useCurrentLocation_afterPicking_switchesBackToGps() = runTest {
        val location = InMemoryLocationProvider().apply { permission = true; gpsPoint = hcm }
        location.updateLocation(daNang, "Đà Nẵng")
        location.refreshFromGps() // bấm "Dùng vị trí hiện tại"

        assertEquals(hcm, location.currentLocation.value)
        assertFalse(location.isManual.value)
    }

    @Test fun noPermission_neverRefreshes() {
        val location = InMemoryLocationProvider()
        assertFalse(location.shouldRefreshOnStart())
    }
}
