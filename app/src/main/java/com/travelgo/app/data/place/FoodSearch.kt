package com.travelgo.app.data.place

import com.travelgo.app.data.model.GeoPoint
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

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

    /** Các từ của tên quán + loại món: bản có dấu và bản bỏ dấu. Bỏ dấu cả chuỗi một lần rồi mới tách từ. */
    private class PlaceWords(val accented: List<String>, val bare: List<String>)

    // Nhớ theo quán (id + tên + loại món): gõ chữ khác không phải tách từ, bỏ dấu lại cho hơn 1.000 quán.
    private val cache = ConcurrentHashMap<String, PlaceWords>()
    private const val MAX_CACHE = 20_000

    private fun wordsOf(place: Place): PlaceWords {
        val key = "${place.id}|${place.name}|${place.tagline}"
        return cache[key] ?: run {
            val text = "${place.name} ${place.tagline}"
            PlaceWords(words(text), FoodPlaces.plain(text).split(SEPARATORS).filter { it.isNotEmpty() })
        }.also {
            if (cache.size > MAX_CACHE) cache.clear()
            cache[key] = it
        }
    }

    /** 0 = không khớp, 1 = mọi chữ khớp phần đầu một từ, 2 = mọi chữ trùng trọn một từ. Ô trống thì khớp hết. */
    fun matchLevel(place: Place, query: String): Int = matchLevel(wordsOf(place), typedWords(query))

    /** Chữ gõ vào, kèm cờ "có dấu" (tính một lần cho cả lượt tìm, không tính lại cho từng quán). */
    private fun typedWords(query: String): List<Pair<String, Boolean>> =
        words(query).map { it to (FoodPlaces.plain(it) != it) }

    private fun matchLevel(place: PlaceWords, typed: List<Pair<String, Boolean>>): Int {
        if (typed.isEmpty()) return 2
        var level = 2
        for ((w, hasMarks) in typed) {
            val list = if (hasMarks) place.accented else place.bare
            if (w in list) continue
            if (list.none { it.startsWith(w) }) return 0
            level = 1
        }
        return level
    }

    /** Giữ các quán khớp [query]: trùng trọn chữ trước, rồi gần [center] trước, tối đa [limit] quán. */
    fun filter(places: List<Place>, query: String, center: GeoPoint, limit: Int = FoodPlaces.MAX_RESULTS): List<Place> {
        val typed = typedWords(query)
        return places.map { it to matchLevel(wordsOf(it), typed) }
            .filter { (_, level) -> level > 0 }
            .sortedWith(compareByDescending<Pair<Place, Int>> { it.second }.thenBy { center.distanceKmTo(it.first.location) })
            .take(limit)
            .map { it.first }
    }

    /** Tách từ sẵn cho các quán (chạy nền khi vừa mở Ăn uống), để lần gõ đầu tiên ra kết quả ngay. */
    fun warmUp(places: List<Place>) {
        places.forEach { wordsOf(it) }
    }
}
