package com.travelgo.app.data.location

import com.travelgo.app.data.model.GeoPoint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nhận biết vị trí ở ngoài Việt Nam để nhắc chọn tỉnh thành. */
class VietnamAreaTest {

    @Test fun citiesAndIslands_areInVietnam() {
        listOf(
            GeoPoint(21.0285, 105.8542), // Hà Nội
            GeoPoint(10.7769, 106.7009), // TP.HCM
            GeoPoint(10.2270, 103.9670), // Phú Quốc
            GeoPoint(8.6830, 106.6070),  // Côn Đảo
            GeoPoint(22.8200, 104.9800), // Hà Giang
            GeoPoint(16.5000, 111.9000), // Hoàng Sa
            GeoPoint(8.6450, 111.9200),  // Trường Sa
        ).forEach { assertTrue("$it phải thuộc Việt Nam", it.isInVietnam()) }
    }

    @Test fun foreignCities_areOutside() {
        listOf(
            GeoPoint(37.4220, -122.0841), // California (vị trí mặc định của máy ảo)
            GeoPoint(11.5600, 104.9200),  // Phnôm Pênh
            GeoPoint(17.9700, 102.6000),  // Viêng Chăn
            GeoPoint(13.7500, 100.5000),  // Bangkok
            GeoPoint(22.8200, 108.3200),  // Nam Ninh
        ).forEach { assertFalse("$it phải ở ngoài Việt Nam", it.isInVietnam()) }
    }
}
