package com.travelgo.app.data.location

import com.travelgo.app.data.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ô tìm kiếm ở màn Chọn vị trí: tỉnh thành, tên tỉnh cũ, thành phố, thị xã. */
class LocationSearchTest {

    // Lấy từ places_vn.tsv (các dòng isTown).
    private val towns = listOf(
        Town("Phan Thiết", GeoPoint(10.929626, 108.104387), 3.7, "Thành phố"),
        Town("Phường Phan Thiết", GeoPoint(10.9320, 108.1000), 3.0, "Thành phố"),
        Town("Hội An", GeoPoint(10.431920, 105.550469), 3.5, "Thị xã · Thị trấn"),
        Town("Hội An", GeoPoint(15.879586, 108.331941), 3.7, "Thành phố"),
        Town("Đà Nẵng", GeoPoint(16.0680, 108.2120), 4.0, "Thành phố"),
        Town("Phường Sa Pa", GeoPoint(22.333368, 103.842661), 3.7, "Thành phố"),
        Town("Phường Bình Thuận", GeoPoint(21.8000, 105.2100), 3.0, "Thành phố"),
    )

    @Test fun emptyQuery_listsThe34Provinces() {
        val r = searchLocations("", towns)
        assertEquals(34, r.size)
        assertTrue(r.all { it.subtitle.isEmpty() })
    }

    @Test fun cityName_withoutAccents_findsTheCity_once() {
        val r = searchLocations("phan thiet", towns)
        assertEquals("Phan Thiết", r.first().name)
        assertEquals("Phường Phan Thiết gần đó bị gộp", 1, r.count { it.name.contains("Phan Thiết") })
    }

    @Test fun oldProvinceName_saysWhereItIsNow() {
        val r = searchLocations("Bình Thuận", towns)
        assertEquals("Bình Thuận", r.first().name)
        assertEquals("Tỉnh cũ, nay thuộc Lâm Đồng", r.first().subtitle)
    }

    @Test fun sameName_morePopularPlaceFirst() {
        val r = searchLocations("hoi an", towns)
        assertEquals(15.879586, r.first().center.lat, 1e-6) // Hội An (Đà Nẵng) trước Hội An (An Giang)
        assertEquals(2, r.size)
    }

    @Test fun provinceName_isNotRepeatedAsCity() {
        val r = searchLocations("da nang", towns)
        assertEquals(listOf("Đà Nẵng"), r.map { it.name })
        assertEquals("", r.first().subtitle)
    }

    @Test fun wardPrefix_isIgnored_andUnknownGivesNothing() {
        assertEquals("Phường Sa Pa", searchLocations("sa pa", towns).first().name)
        assertTrue(searchLocations("xyz", towns).isEmpty())
    }

    @Test fun emptyQuery_showsCurrentTownFirst() {
        val phanThiet = GeoPoint(10.928, 108.102)
        val r = withCurrentFirst(searchLocations("", towns), "", "Phan Thiết", phanThiet)
        assertEquals("Phan Thiết", r.first().name)
        assertEquals("Vị trí đang chọn", r.first().subtitle)
        // Đang ở một tỉnh thành có sẵn trong danh sách, hoặc đang gõ tìm: giữ nguyên, không thêm dòng.
        val provinces = searchLocations("", towns)
        assertEquals(provinces, withCurrentFirst(provinces, "", "Đà Nẵng", GeoPoint.DEFAULT))
        assertEquals(provinces, withCurrentFirst(provinces, "da", "Phan Thiết", phanThiet))
    }
}
