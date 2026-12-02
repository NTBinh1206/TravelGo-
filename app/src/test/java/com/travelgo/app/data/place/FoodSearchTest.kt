package com.travelgo.app.data.place

import com.travelgo.app.data.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ô tìm quán ở mục Ăn uống: khớp tên, món; có dấu thì so có dấu; khớp trọn chữ xếp trước. */
class FoodSearchTest {
    private fun quan(id: String, name: String, tagline: String, lat: Double = 10.7769) =
        Place(id, name, FoodPlaces.QUAN_AN, "", lat, 106.7009, 0.0, 45, tagline = tagline)

    private val phoHung = quan("1", "Phở Hùng", "Quán ăn · Món Việt")
    private val gocPho = quan("2", "Góc Phố", "Quán cà phê")
    private val phongTra = quan("3", "Phòng trà Đồng Dao", "Quán nước")

    @Test fun accentedQuery_matchesOnlyAccentedWord() {
        assertEquals(2, FoodSearch.matchLevel(phoHung, "phở"))
        assertEquals(0, FoodSearch.matchLevel(gocPho, "phở"))
        // không dấu thì so bỏ dấu: ra cả "phở" lẫn "phố"
        assertEquals(2, FoodSearch.matchLevel(phoHung, "pho"))
        assertEquals(2, FoodSearch.matchLevel(gocPho, "pho"))
    }

    @Test fun eachWordMustStartAWord_typingHalfwayStillMatches() {
        assertEquals(1, FoodSearch.matchLevel(gocPho, "ca ph"))
        assertEquals(2, FoodSearch.matchLevel(phoHung, "Mon Viet"))
        assertEquals(0, FoodSearch.matchLevel(phongTra, "ong"))
        assertEquals(2, FoodSearch.matchLevel(phongTra, "   "))
    }

    @Test fun filter_wholeWordFirst_thenNearest() {
        val center = GeoPoint(10.7769, 106.7009)
        val near = quan("a", "Phòng trà gần", "Quán nước", lat = 10.7770)   // "pho" chỉ khớp đầu từ "phong"
        val far = quan("b", "Phở xa", "Quán ăn", lat = 10.7900)             // "pho" trùng trọn chữ "phở"
        val other = quan("c", "Bún bò", "Quán ăn", lat = 10.7771)
        assertEquals(listOf("b", "a"), FoodSearch.filter(listOf(near, far, other), "pho", center).map { it.id })
    }
}
