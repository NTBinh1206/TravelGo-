package com.travelgo.app.data.location

import com.travelgo.app.data.model.GeoPoint

/**
 * Tỉnh cũ trước khi sáp nhập (Nghị quyết 202/2025/QH15): tên cũ, tỉnh mới ([now]), toạ độ tỉnh lỵ cũ.
 * Người dùng hay gõ tên cũ (Bình Thuận, Quảng Nam, Vũng Tàu...), nên màn Chọn vị trí vẫn tìm ra.
 * Giữ giống OLD_PROVINCES trong bản web (docs/app/js/geo.js).
 */
data class OldProvince(val name: String, val now: String, val center: GeoPoint)

val oldProvinces: List<OldProvince> = listOf(
    OldProvince("Hà Giang", "Tuyên Quang", GeoPoint(22.8156, 104.9818)),
    OldProvince("Yên Bái", "Lào Cai", GeoPoint(21.7227, 104.9113)),
    OldProvince("Bắc Kạn", "Thái Nguyên", GeoPoint(22.1390, 105.8309)),
    OldProvince("Vĩnh Phúc", "Phú Thọ", GeoPoint(21.3084, 105.5935)),
    OldProvince("Hòa Bình", "Phú Thọ", GeoPoint(20.8213, 105.3429)),
    OldProvince("Bắc Giang", "Bắc Ninh", GeoPoint(21.2804, 106.2143)),
    OldProvince("Thái Bình", "Hưng Yên", GeoPoint(20.4751, 106.3128)),
    OldProvince("Hải Dương", "Hải Phòng", GeoPoint(20.9380, 106.3351)),
    OldProvince("Hà Nam", "Ninh Bình", GeoPoint(20.5377, 105.9347)),
    OldProvince("Nam Định", "Ninh Bình", GeoPoint(20.4230, 106.1726)),
    OldProvince("Quảng Bình", "Quảng Trị", GeoPoint(17.4599, 106.6122)),
    OldProvince("Quảng Nam", "Đà Nẵng", GeoPoint(15.5638, 108.4822)),
    OldProvince("Kon Tum", "Quảng Ngãi", GeoPoint(14.3458, 108.0041)),
    OldProvince("Bình Định", "Gia Lai", GeoPoint(13.7763, 109.2236)),
    OldProvince("Ninh Thuận", "Khánh Hòa", GeoPoint(11.5679, 108.9894)),
    OldProvince("Đắk Nông", "Lâm Đồng", GeoPoint(12.0111, 107.7116)),
    OldProvince("Bình Thuận", "Lâm Đồng", GeoPoint(10.9296, 108.1044)),
    OldProvince("Phú Yên", "Đắk Lắk", GeoPoint(13.0846, 109.2996)),
    OldProvince("Bình Dương", "TP. Hồ Chí Minh", GeoPoint(10.9809, 106.6537)),
    OldProvince("Bà Rịa - Vũng Tàu", "TP. Hồ Chí Minh", GeoPoint(10.3479, 107.0745)),
    OldProvince("Bình Phước", "Đồng Nai", GeoPoint(11.5349, 106.8832)),
    OldProvince("Long An", "Tây Ninh", GeoPoint(10.5373, 106.4086)),
    OldProvince("Sóc Trăng", "Cần Thơ", GeoPoint(9.6027, 105.9733)),
    OldProvince("Hậu Giang", "Cần Thơ", GeoPoint(9.7841, 105.4677)),
    OldProvince("Bến Tre", "Vĩnh Long", GeoPoint(10.2361, 106.3764)),
    OldProvince("Trà Vinh", "Vĩnh Long", GeoPoint(9.9377, 106.3400)),
    OldProvince("Tiền Giang", "Đồng Tháp", GeoPoint(10.3585, 106.3643)),
    OldProvince("Bạc Liêu", "Cà Mau", GeoPoint(9.2855, 105.7239)),
    OldProvince("Kiên Giang", "An Giang", GeoPoint(10.0107, 105.0833)),
)

/**
 * Thành phố, thị xã trong bộ dữ liệu (dòng isTown của places_vn.tsv).
 * [plain] (tên bỏ dấu) và [bare] (bỏ thêm chữ Phường, Xã...) tính sẵn một lần khi tạo,
 * để mỗi lần gõ chỉ còn so chuỗi, không phải bỏ dấu lại 1.829 tên.
 */
data class Town(
    val name: String,
    val center: GeoPoint,
    val score: Double = 3.0,
    val tagline: String = "Thành phố",
    val plain: String = name.noAccent(),
) {
    val bare: String = plain.replace(TOWN_PREFIX, "")
}

/** Một dòng trong danh sách của màn Chọn vị trí. [subtitle] rỗng với 34 tỉnh thành. */
data class LocationOption(val name: String, val center: GeoPoint, val subtitle: String = "") {
    val key: String get() = "$name|${center.lat}|${center.lng}"
}

private val TOWN_PREFIX = Regex("^(thanh pho|tp\\.?|thi xa|thi tran|phuong|xa)\\s+")
private const val SAME_PLACE_KM = 10.0

/** Tên bỏ dấu của 34 tỉnh và các tỉnh cũ, tính một lần. */
private val provincePlain: List<Pair<Province, String>> by lazy { vietnamProvinces.map { it to it.name.noAccent() } }
private val oldPlain: List<Pair<OldProvince, String>> by lazy { oldProvinces.map { it to it.name.noAccent() } }

/**
 * Tìm vị trí cho màn Chọn vị trí, giống searchLocations() của bản web:
 * 34 tỉnh thành, rồi tên tỉnh cũ ("Bình Thuận" → "Tỉnh cũ, nay thuộc Lâm Đồng"),
 * rồi thành phố, thị xã trong [towns] (gõ "phan thiet" ra Phan Thiết).
 * Bỏ chữ Phường, Xã khi so khớp. Tên trùng cách nhau dưới 10 km chỉ giữ một.
 * Trùng tên ở hai nơi (Hội An ở Đà Nẵng và ở An Giang) thì nơi có độ nổi bật cao hơn lên trước.
 */
fun searchLocations(query: String, towns: List<Town>, maxTowns: Int = 8): List<LocationOption> {
    val q = query.trim().noAccent().replace(TOWN_PREFIX, "")
    val provinceHits = provincePlain.filter { q.isEmpty() || it.second.contains(q) }
    val provinces = provinceHits.map { LocationOption(it.first.name, it.first.center) }
    if (q.length < 2) return provinces

    val oldHits = oldPlain.filter { it.second.contains(q) }
    val old = oldHits.map { (o, _) -> LocationOption(o.name, o.center, "Tỉnh cũ, nay thuộc ${o.now}") }

    class Hit(val town: Town, val rank: Int)
    val hits = towns.mapNotNull { t ->
        val rank = when {
            t.bare == q -> 0
            t.bare.startsWith(q) -> 1
            t.plain.contains(q) -> 2
            else -> return@mapNotNull null
        }
        Hit(t, rank)
    }.sortedWith(
        compareBy<Hit>({ it.rank }, { it.town.bare != it.town.plain }, { -it.town.score }, { it.town.name.length }),
    )

    // Đã liệt kê (tên bỏ dấu, toạ độ): để bỏ thành phố trùng tên ở gần đó.
    val taken = ArrayList<Pair<String, GeoPoint>>()
    provinceHits.forEach { taken += it.second to it.first.center }
    oldHits.forEach { taken += it.second to it.first.center }
    val out = ArrayList<LocationOption>()
    for (h in hits) {
        val dup = taken.any { it.first == h.town.bare && it.second.distanceKmTo(h.town.center) < SAME_PLACE_KM }
        if (dup) continue
        out += LocationOption(h.town.name, h.town.center, h.town.tagline.ifBlank { "Thành phố" })
        taken += h.town.bare to h.town.center
        if (out.size >= maxTowns) break
    }
    return provinces + old + out
}

/**
 * Ô tìm kiếm trống thì danh sách chỉ có 34 tỉnh thành. Nếu vị trí đang chọn là một thành phố, thị xã
 * (ví dụ Phan Thiết) thì không có trong đó, người dùng không thấy mình đang ở đâu: đưa nó lên đầu danh sách.
 */
fun withCurrentFirst(options: List<LocationOption>, query: String, name: String?, center: GeoPoint?): List<LocationOption> {
    if (query.isNotBlank() || name.isNullOrBlank() || center == null) return options
    if (options.any { it.name == name }) return options
    return listOf(LocationOption(name, center, "Vị trí đang chọn")) + options
}
