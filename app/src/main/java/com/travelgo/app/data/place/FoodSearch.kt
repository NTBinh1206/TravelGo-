package com.travelgo.app.data.place

import com.travelgo.app.data.model.GeoPoint
import java.text.Normalizer

/**
 * Tìm quán theo tên hoặc món trong mục Ăn uống ở Khám phá. Cùng cách khớp với hàm foodMatch của bản web.
 *  - Gõ có dấu thì so có dấu: "phở" không ra quán "Góc Phố". Gõ không dấu thì so bỏ dấu: "pho" ra cả hai.
 *  - Mỗi chữ gõ vào phải khớp phần đầu một từ trong tên quán hoặc loại món, nên đang gõ dở "ca ph" vẫn ra "Cà phê",
 *    còn "ong" không ra "Phòng trà".
 *  - Quán có chữ trùng trọn được xếp trước, rồi tới quán gần hơn.
 */
object FoodSearch {
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

    /** "Phở Hùng · Món Việt" → [phở, hùng, món, việt]: chữ thường, giữ dấu. */
    fun words(s: String): List<String> =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFC).split(SEPARATORS).filter { it.isNotEmpty() }

    /** 0 = không khớp, 1 = mọi chữ khớp phần đầu một từ, 2 = mọi chữ trùng trọn một từ. Ô trống thì khớp hết. */
    fun matchLevel(place: Place, query: String): Int {
        val typed = words(query)
        if (typed.isEmpty()) return 2
        val accented = words("${place.name} ${place.tagline}")
        val bare = accented.map { FoodPlaces.plain(it) }
        var level = 2
        for (w in typed) {
            val list = if (FoodPlaces.plain(w) != w) accented else bare
            if (w in list) continue
            if (list.none { it.startsWith(w) }) return 0
            level = 1
        }
        return level
    }

    /** Giữ các quán khớp [query]: trùng trọn chữ trước, rồi gần [center] trước, tối đa [limit] quán. */
    fun filter(places: List<Place>, query: String, center: GeoPoint, limit: Int = FoodPlaces.MAX_RESULTS): List<Place> =
        places.map { it to matchLevel(it, query) }
            .filter { (_, level) -> level > 0 }
            .sortedWith(compareByDescending<Pair<Place, Int>> { it.second }.thenBy { center.distanceKmTo(it.first.location) })
            .take(limit)
            .map { it.first }
}
