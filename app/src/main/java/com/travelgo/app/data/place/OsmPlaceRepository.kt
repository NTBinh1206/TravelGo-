package com.travelgo.app.data.place

import android.content.Context
import android.util.Log
import com.travelgo.app.data.location.LocationProvider
import com.travelgo.app.data.location.Town
import com.travelgo.app.data.model.GeoPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Dữ liệu địa điểm thật, thay cho FakePlaceRepository (Người 2).
 * - Gần bạn / Khám phá: bộ dữ liệu OSM toàn Việt Nam làm sẵn trong app (PlaceDataset, assets/places_vn.tsv),
 *   chạy ngay, không cần mạng.
 * - Tìm kiếm: tìm ngay trong bộ dữ liệu (không dấu). Ít kết quả quá thì hỏi thêm Nominatim (OSM, cần mạng).
 * - Ảnh: điểm có bài Wikipedia / mã Wikidata thì hỏi Wikipedia (cần mạng; mạng chậm thì hiện thẻ trước, ảnh có ở lần sau).
 * - Quán ăn, quán nước: bộ dữ liệu làm sẵn (FoodDataset, assets/food_vn.tsv); vùng nào không có thì hỏi
 *   Overpass quanh vị trí (cần mạng). Giữ kết quả 30 phút. Xem [FoodPlaces].
 * - Lưu tạm mọi điểm đã trả về theo id, để màn Lộ trình (08) gọi getPlacesByIds() lấy lại được.
 */
class OsmPlaceRepository(
    context: Context,
    private val location: LocationProvider,
) : PlaceRepository {

    private val dataset = PlaceDataset(context.applicationContext)
    private val foodDataset = FoodDataset(context.applicationContext)
    private val byId = ConcurrentHashMap<String, Place>()
    private val wikiCache = ConcurrentHashMap<String, WikiInfo>()
    private val nominatimCache = ConcurrentHashMap<String, CacheEntry>()
    private val foodCache = ConcurrentHashMap<String, Pair<Long, List<Place>>>()
    // Mọi quán trong 10 km đã phân loại, cho ô tìm quán: gõ tiếp chữ khác không phải phân loại lại.
    private val allFoodCache = ConcurrentHashMap<String, Pair<Long, List<Place>>>()
    private val allFoodJobs = ConcurrentHashMap<String, Deferred<List<Place>>>()

    private val nominatimLock = Mutex()
    /**
     * Trang chủ và Khám phá cùng hỏi quán ở cùng một chỗ: dùng chung một yêu cầu, không gửi 2 lần.
     * Chỗ khác nhau (vd. GPS cũ và tỉnh vừa chọn) thì chạy riêng, không phải chờ nhau.
     */
    private val foodInFlight = ConcurrentHashMap<String, Deferred<List<Place>>>()
    private var lastNominatimCall = 0L

    // Tải ảnh Wikipedia chạy nền: màn hình không phải chờ, ảnh về thì lưu lại cho lần sau.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class CacheEntry(val time: Long, val raw: List<RawPlace>)

    // ---------------- Gần bạn ----------------

    // Lọc, chấm điểm vài nghìn điểm: làm ở luồng nền (Dispatchers.Default) để giao diện không bị đứng.
    override suspend fun getNearbyPlaces(center: GeoPoint, radiusKm: Int): List<Place> = withContext(Dispatchers.Default) {
        val raw = dataset.all().asSequence()
            .filter { !it.isTown }
            .filter { it.distanceTo(center) <= radiusKm }
            .map { it.toRaw() }
            .toList()
            .distinctNearby()
            .sortedByDescending { it.rank() }
        // Bỏ các điểm quá nhỏ (điểm nổi bật thấp, thường là dữ liệu OSM gắn nhầm) khi quanh đó đủ điểm đáng đi.
        val worthy = raw.filter { it.rank() >= MIN_WORTHY_SCORE }
        val places = buildPlaces((if (worthy.size >= MIN_WORTHY_COUNT) worthy else raw).take(MAX_NEARBY), nearMe = true)
        Log.d(TAG, "Gần bạn: ${places.size} điểm quanh $center (bán kính $radiusKm km)")
        places
    }

    // ---------------- Tìm kiếm ----------------

    override suspend fun searchPlaces(query: String): List<Place> {
        val q = PlaceDataset.plain(query)
        if (q.length < 2) return emptyList()
        val me = location.currentLocation.value ?: GeoPoint.DEFAULT
        val words = q.split(' ').filter { it.isNotBlank() }

        // 1. Tìm ngay trong bộ dữ liệu: tên chứa đủ mọi từ đã gõ (không dấu).
        val entries = dataset.all()
        val local = withContext(Dispatchers.Default) {
            entries.asSequence()
                .filter { e -> words.all { e.plainName.contains(it) } }
                .sortedWith(
                    compareByDescending<PlaceDataset.Entry> { it.plainName == q }   // trùng hẳn tên
                        .thenByDescending { it.plainName.startsWith(q) }          // bắt đầu bằng từ khoá
                        .thenByDescending { it.isTown }                           // thành phố lên trước
                        .thenBy { it.distanceTo(me) / 50 + (5 - it.score) },             // gần + nổi bật
                )
                .take(MAX_SEARCH)
                .map { it.toRaw() }
                .toList()
        }

        // 2. Ít kết quả quá thì hỏi thêm Nominatim. Mất mạng mà vẫn có kết quả trong máy thì bỏ qua lỗi.
        val online = if (local.size >= MIN_LOCAL_RESULTS) {
            emptyList()
        } else {
            try {
                searchNominatim(query.trim(), me)
            } catch (e: Exception) {
                if (local.isEmpty()) throw e
                Log.w(TAG, "Nominatim lỗi, chỉ dùng kết quả trong máy", e)
                emptyList()
            }
        }
        val localIds = local.mapTo(HashSet()) { it.id }
        val places = buildPlaces(local + online.filter { it.id !in localIds })
        Log.d(TAG, "Tìm \"$query\": ${local.size} trong máy + ${online.size} từ Nominatim")
        return places
    }

    private suspend fun searchNominatim(q: String, me: GeoPoint): List<RawPlace> {
        val key = q.lowercase()
        nominatimCache[key]?.takeIf { it.isFresh() }?.let { return it.raw }
        // viewbox quanh người dùng (~1 độ ≈ 110 km), bounded=0: chỉ ưu tiên, không giới hạn.
        val viewbox = String.format(
            Locale.US, "%.4f,%.4f,%.4f,%.4f", me.lng - 1, me.lat + 1, me.lng + 1, me.lat - 1,
        )
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2" +
            "&q=${OsmHttp.encode(q)}&countrycodes=vn&accept-language=vi" +
            "&addressdetails=1&extratags=1&namedetails=1&limit=$MAX_SEARCH" +
            "&viewbox=$viewbox&bounded=0"
        return parseNominatim(callNominatim(url)).also { nominatimCache[key] = CacheEntry(now(), it) }
    }

    // ---------------- Theo id (màn Lộ trình) ----------------

    override suspend fun getPlacesByIds(ids: List<String>): List<Place> {
        // Ví dụ app bị tắt rồi mở lại thẳng màn 08: lấy lại từ bộ dữ liệu, không có thì hỏi OSM.
        val missing = ids.filter { !byId.containsKey(it) }
        if (missing.isNotEmpty()) {
            val fromDataset = missing.mapNotNull { dataset.byId(it)?.toRaw() }
            if (fromDataset.isNotEmpty()) buildPlaces(fromDataset)
            missing.filter { !byId.containsKey(it) }
                .mapNotNull { foodDataset.byId(it)?.toFoodPlace() }
                .forEach { byId[it.id] = it }
            val stillMissing = missing.filter { id ->
                !byId.containsKey(id) && id.length > 1 && id[0] in "nwr" && id.drop(1).all(Char::isDigit)
            }
            if (stillMissing.isNotEmpty()) {
                runCatching {
                    val (food, others) = parseOverpass(postOverpass(lookupQuery(stillMissing)))
                        .partition { FoodPlaces.isFoodAmenity(it.tags) } // quán đã đóng cửa thì bỏ hẳn
                    food.mapNotNull { it.toFoodPlace() }.forEach { byId[it.id] = it }
                    buildPlaces(others)
                }
                    .onFailure { Log.w(TAG, "Không tải lại được $stillMissing", it) }
            }
        }
        return ids.mapNotNull { byId[it] }
    }

    // ---------------- Ăn uống ----------------

    override suspend fun getFoodPlaces(center: GeoPoint): List<Place> {
        // Làm tròn khoảng 1 km: xê dịch ít thì dùng lại kết quả cũ, không hỏi lại máy chủ.
        val key = String.format(Locale.US, "%.2f,%.2f", center.lat, center.lng)
        foodCache[key]?.let { (time, list) -> if (now() - time < CACHE_TTL_MS) return list }

        // Có sẵn trong app (assets/food_vn.tsv) thì dùng luôn, không cần mạng.
        val bundled = foodDataset.near(center, FoodPlaces.RADIUS_M / 1000.0)
        if (bundled.isNotEmpty()) {
            // Xếp theo khoảng cách trước rồi mới phân loại, dừng khi đủ 60 quán: TP.HCM có khoảng 3.600 quán
            // trong 10 km, phân loại hết ở luồng giao diện từng làm app đứng khoảng 10 giây.
            val places = withContext(Dispatchers.Default) {
                bundled.sortedBy { center.distanceKmTo(GeoPoint(it.lat, it.lng)) }
                    .asSequence()
                    .mapNotNull { it.toFoodPlace() }
                    .take(FoodPlaces.MAX_RESULTS)
                    .toList()
            }
            places.forEach { byId[it.id] = it }
            foodCache[key] = now() to places
            return places
        }

        // Không có (chưa tạo file, hoặc vùng file chưa phủ): hỏi Overpass.
        val request = foodInFlight.computeIfAbsent(key) {
            scope.async(start = CoroutineStart.LAZY) { fetchFood(center, key) }
        }
        try {
            return request.await()
        } finally {
            foodInFlight.remove(key, request) // xong hoặc lỗi thì lần sau hỏi lại từ đầu
        }
    }

    /**
     * Ô tìm quán ở mục Ăn uống: lọc trên MỌI quán trong 10 km (TP.HCM khoảng 3.600 quán), không chỉ 60 quán gần nhất,
     * để gõ "phở" vẫn ra quán phở xa hơn. Phân loại và lọc đều ở luồng nền.
     */
    override suspend fun searchFood(center: GeoPoint, query: String): List<Place> {
        // Ngoài vùng có sẵn dữ liệu: lọc trong các quán hỏi được từ Overpass.
        val all = allFoodNear(center) ?: return FoodSearch.filter(getFoodPlaces(center), query, center)
        val found = withContext(Dispatchers.Default) { FoodSearch.filter(all, query, center) }
        found.forEach { byId[it.id] = it }
        Log.d(TAG, "Tìm quán \"$query\": ${found.size} quán quanh $center")
        return found
    }

    override suspend fun prepareFoodSearch(center: GeoPoint) {
        runCatching { allFoodNear(center) }
    }

    /**
     * Mọi quán trong 10 km đã phân loại và tách từ sẵn để tìm. Lần đầu mất vài giây trên máy yếu, nên làm ngầm ngay
     * khi mở mục Ăn uống ([prepareFoodSearch]); ô tìm gọi tới thì chờ đúng việc đang làm đó, không làm lại.
     * null = chỗ này không có trong dữ liệu đóng sẵn.
     */
    private suspend fun allFoodNear(center: GeoPoint): List<Place>? {
        val bundled = foodDataset.near(center, FoodPlaces.RADIUS_M / 1000.0)
        if (bundled.isEmpty()) return null
        val key = String.format(Locale.US, "%.2f,%.2f", center.lat, center.lng)
        allFoodCache[key]?.takeIf { (time, _) -> now() - time < CACHE_TTL_MS }?.let { return it.second }
        val job = allFoodJobs.computeIfAbsent(key) {
            scope.async(Dispatchers.Default, start = CoroutineStart.LAZY) {
                try {
                    val started = now()
                    val all = bundled.mapNotNull { it.toFoodPlace() }
                    FoodSearch.warmUp(all)
                    allFoodCache[key] = now() to all
                    Log.d(TAG, "Chuẩn bị tìm quán: ${all.size} quán quanh $center trong ${now() - started} ms")
                    all
                } finally {
                    allFoodJobs.remove(key) // xong hoặc lỗi thì lần sau làm lại từ đầu
                }
            }
        }
        return job.await()
    }

    private suspend fun fetchFood(center: GeoPoint, key: String): List<Place> {
        val json = postOverpass(FoodPlaces.overpassQuery(center.lat, center.lng))
        val places = withContext(Dispatchers.Default) {
            parseOverpass(json)
                .mapNotNull { it.toFoodPlace() }
                .distinctBy { it.id }
                .sortedBy { center.distanceKmTo(it.location) }
                .take(FoodPlaces.MAX_RESULTS)
        }
        places.forEach { byId[it.id] = it }
        foodCache[key] = now() to places
        Log.d(TAG, "Ăn uống: ${places.size} quán quanh $center")
        return places
    }

    private fun FoodDataset.Entry.toFoodPlace(): Place? {
        val category = FoodPlaces.categoryOf(tags) ?: return null
        return Place(
            id = id,
            name = name,
            category = category,
            address = address.ifBlank { location.placeName.value.orEmpty() },
            lat = lat,
            lng = lng,
            score = 0.0,
            stayMinutes = FoodPlaces.stayMinutes(category),
            imageUrl = "",
            tagline = FoodPlaces.tagline(tags),
        )
    }

    /** null nếu không phải quán ăn uống. */
    private fun RawPlace.toFoodPlace(): Place? {
        val category = FoodPlaces.categoryOf(tags) ?: return null
        return Place(
            id = id,
            name = name,
            category = category,
            address = FoodPlaces.address(tags).ifBlank { location.placeName.value.orEmpty() },
            lat = lat,
            lng = lng,
            score = 0.0, // OSM không có điểm đánh giá quán
            stayMinutes = FoodPlaces.stayMinutes(category),
            imageUrl = WikipediaClient.imageFromTags(tags),
            tagline = FoodPlaces.tagline(tags),
        )
    }

    // ---------------- Trang chủ ----------------

    override suspend fun getFeaturedDestinations(): List<Place> = featured.also { list ->
        list.forEach { byId[it.id] = it }
    }

    // ---------------- Chi tiết địa điểm ----------------

    @Volatile private var towns: List<Town>? = null

    /** Đọc một lần, chạy nền (bỏ dấu sẵn 1.829 tên), các lần sau dùng lại. */
    override suspend fun getTowns(): List<Town> = towns ?: withContext(Dispatchers.Default) {
        dataset.all().filter { it.isTown }
            .map { Town(it.name, GeoPoint(it.lat, it.lng), it.score, it.tagline, plain = it.plainName) }
    }.also { towns = it }

    override suspend fun getWikiInfo(placeId: String): WikiInfo? {
        // Đã có đoạn giới thiệu (tải lúc hiện danh sách) thì dùng luôn, không hỏi lại Wikipedia.
        wikiCache[placeId]?.takeIf { it.description.isNotBlank() }?.let { return it }
        val tags = dataset.byId(placeId)?.toRaw()?.tags.orEmpty()
        if (tags.isEmpty()) return wikiCache[placeId]
        val found = runCatching { WikipediaClient.fetch(mapOf(placeId to tags)) }
            .onFailure { Log.w(TAG, "Wikipedia lỗi khi mở chi tiết $placeId", it) }
            .getOrDefault(emptyMap())
        wikiCache.putAll(found)
        return found[placeId] ?: wikiCache[placeId]
    }

    // =====================================================================

    /**
     * Một địa điểm thô, chưa thành Place.
     * Điểm từ bộ dữ liệu có sẵn loại/nhãn/điểm/ảnh; điểm từ Nominatim thì tính từ thẻ OSM ([tags]).
     */
    private data class RawPlace(
        val id: String,
        val name: String,
        val lat: Double,
        val lng: Double,
        val tags: Map<String, String>,
        val address: String,
        val category: String? = null,
        val tagline: String? = null,
        val score: Double? = null,
        val image: String = "",
    )

    private fun RawPlace.rank(): Double = score ?: OsmCategory.score(tags)

    /**
     * [nearMe] = true: các điểm quanh vị trí người dùng, thiếu địa chỉ thì ghi tạm tên tỉnh đang chọn.
     * Kết quả tìm kiếm (có thể ở tỉnh khác) thì để trống.
     */
    private suspend fun buildPlaces(raw: List<RawPlace>, nearMe: Boolean = false): List<Place> {
        loadWikipedia(raw)
        val fallbackAddress = if (nearMe) location.placeName.value.orEmpty() else ""

        return raw.map { r ->
            val category = r.category ?: OsmCategory.of(r.tags, r.name)
            val info = wikiCache[r.id]
            Place(
                id = r.id,
                name = r.name,
                category = category,
                address = r.address.ifBlank { fallbackAddress },
                lat = r.lat,
                lng = r.lng,
                score = r.rank(),
                stayMinutes = estimateStayMinutes(r.name, category),
                imageUrl = r.image.ifBlank { info?.imageUrl?.takeIf { it.isNotBlank() } ?: WikipediaClient.imageFromTags(r.tags) },
                tagline = r.tagline ?: OsmCategory.tagline(r.tags, category),
            ).also { byId[it.id] = it }
        }
    }

    /**
     * Hỏi Wikipedia ảnh + mô tả cho các điểm chưa có, chờ tối đa [WIKI_WAIT_MS].
     * Quá thời gian thì vẫn trả danh sách (chưa có ảnh); việc tải tiếp chạy nền và lưu vào wikiCache.
     */
    private suspend fun loadWikipedia(raw: List<RawPlace>) {
        val need = raw.filter {
            it.image.isBlank() && !wikiCache.containsKey(it.id) &&
                (it.tags.containsKey("wikipedia") || it.tags.containsKey("wikidata"))
        }.associate { it.id to it.tags }
        if (need.isEmpty()) return
        val job = scope.async {
            runCatching { WikipediaClient.fetch(need) }
                .onFailure { Log.w(TAG, "Wikipedia lỗi", it) }
                .getOrDefault(emptyMap())
                .also { found ->
                    wikiCache.putAll(found)
                    Log.d(TAG, "Wikipedia: ${found.size}/${need.size} điểm, có ảnh ${found.values.count { it.imageUrl.isNotBlank() }}")
                }
        }
        withTimeoutOrNull(WIKI_WAIT_MS) { job.await() }
    }

    // ---------------- Overpass ----------------

    /** Lấy lại các điểm theo id: "n123" = node, "w123" = way, "r123" = relation. */
    private fun lookupQuery(ids: List<String>): String {
        fun part(prefix: Char, type: String): String {
            val nums = ids.filter { it.firstOrNull() == prefix }.mapNotNull { it.drop(1).toLongOrNull() }
            return if (nums.isEmpty()) "" else "$type(id:${nums.joinToString(",")});"
        }
        return "[out:json][timeout:25];(${part('n', "node")}${part('w', "way")}${part('r', "relation")});out center tags;"
    }

    /** Lấy quán ăn uống, hoặc lấy lại điểm theo id mà bộ dữ liệu không có. Lỗi thì thử máy chủ dự phòng. */
    private suspend fun postOverpass(query: String): String {
        var last: Exception? = null
        for (server in OVERPASS_SERVERS) {
            try {
                return OsmHttp.postForm(server, mapOf("data" to query), readTimeoutMs = 30_000)
            } catch (e: Exception) {
                Log.w(TAG, "Overpass $server lỗi", e)
                last = e
            }
        }
        throw last ?: java.io.IOException("Overpass lỗi")
    }

    private fun parseOverpass(json: String): List<RawPlace> {
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<RawPlace>(elements.length())
        for (i in 0 until elements.length()) {
            val e = elements.getJSONObject(i)
            val tags = e.optJSONObject("tags")?.toStringMap() ?: continue
            val name = tags["name:vi"] ?: tags["name"] ?: continue
            val center = e.optJSONObject("center")
            val lat = center?.optDouble("lat") ?: e.optDouble("lat")
            val lng = center?.optDouble("lon") ?: e.optDouble("lon")
            if (lat.isNaN() || lng.isNaN()) continue
            val prefix = when (e.optString("type")) { "node" -> "n"; "way" -> "w"; else -> "r" }
            out += RawPlace("$prefix${e.getLong("id")}", name, lat, lng, tags, addressFromTags(tags))
        }
        return out
    }

    private fun addressFromTags(tags: Map<String, String>): String =
        listOfNotNull(
            tags["addr:district"] ?: tags["addr:subdistrict"],
            tags["addr:city"] ?: tags["addr:province"],
        ).distinct().joinToString(", ")

    private fun PlaceDataset.Entry.toRaw() = RawPlace(
        id = id,
        name = name,
        lat = lat,
        lng = lng,
        // Cột wikipedia: "vi:Tên bài" (bài Wikipedia) hoặc "Q123" (chỉ có mã Wikidata). Dùng để lấy ảnh khi thiếu.
        tags = when {
            wikipedia.isBlank() -> emptyMap()
            wikipedia.matches(WIKIDATA_ID) -> mapOf("wikidata" to wikipedia)
            else -> mapOf("wikipedia" to wikipedia)
        },
        address = address,
        category = category,
        tagline = tagline,
        score = score,
        image = imageUrl,
    )

    private fun PlaceDataset.Entry.distanceTo(p: GeoPoint) = GeoPoint(lat, lng).distanceKmTo(p)

    /** Cùng tên và cách nhau dưới 300 m (ví dụ 1 bãi biển vừa là điểm vừa là vùng): giữ 1. */
    private fun List<RawPlace>.distinctNearby(): List<RawPlace> {
        val kept = mutableListOf<RawPlace>()
        for (p in sortedByDescending { it.rank() }) {
            val dup = kept.any {
                it.name.equals(p.name, ignoreCase = true) &&
                    GeoPoint(it.lat, it.lng).distanceKmTo(GeoPoint(p.lat, p.lng)) < 0.3
            }
            if (!dup) kept += p
        }
        return kept
    }

    // ---------------- Nominatim ----------------

    /** Nominatim chỉ cho gọi tối đa 1 lần mỗi giây: chờ đủ khoảng cách rồi mới gọi. */
    private suspend fun callNominatim(url: String): String = nominatimLock.withLock {
        val wait = lastNominatimCall + NOMINATIM_GAP_MS - now()
        if (wait > 0) delay(wait)
        try {
            OsmHttp.get(url)
        } finally {
            lastNominatimCall = now()
        }
    }

    private fun parseNominatim(json: String): List<RawPlace> {
        val arr = JSONArray(json)
        val out = ArrayList<RawPlace>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val prefix = when (o.optString("osm_type")) { "node" -> "n"; "way" -> "w"; "relation" -> "r"; else -> continue }
            val names = o.optJSONObject("namedetails")?.toStringMap().orEmpty()
            val name = names["name:vi"] ?: names["name"] ?: o.optString("name").takeIf { it.isNotBlank() } ?: continue
            // Gộp extratags với "category=type" của Nominatim thành bộ thẻ giống Overpass.
            val tags = o.optJSONObject("extratags")?.toStringMap().orEmpty().toMutableMap()
            val cat = o.optString("category")
            val type = o.optString("type")
            if (cat.isNotBlank() && type.isNotBlank()) tags.putIfAbsent(cat, type)
            tags.putIfAbsent("name", name)
            val lat = o.optString("lat").toDoubleOrNull() ?: continue
            val lng = o.optString("lon").toDoubleOrNull() ?: continue
            val addr = o.optJSONObject("address")?.toStringMap().orEmpty()
            val address = listOfNotNull(
                addr["city_district"] ?: addr["suburb"] ?: addr["county"],
                addr["city"] ?: addr["town"] ?: addr["state"],
            ).filter { it != name }.distinct().joinToString(", ")
            out += RawPlace("$prefix${o.getLong("osm_id")}", name, lat, lng, tags, address)
        }
        return out
    }

    // ---------------- Tiện ích ----------------

    private fun CacheEntry.isFresh() = now() - time < CACHE_TTL_MS
    private fun now() = System.currentTimeMillis()

    private fun JSONObject.toStringMap(): Map<String, String> {
        val map = HashMap<String, String>(length())
        keys().forEach { k -> map[k] = optString(k) }
        return map
    }

    private companion object {
        const val TAG = "TravelGo"
        val WIKIDATA_ID = Regex("Q\\d+")
        const val MAX_NEARBY = 60
        const val MAX_SEARCH = 20
        const val MIN_WORTHY_SCORE = 3.0   // dưới mức này coi là "điểm quá nhỏ"
        const val MIN_WORTHY_COUNT = 20    // quanh đó có ít nhất ngần này điểm đáng đi thì mới bỏ điểm nhỏ
        const val MIN_LOCAL_RESULTS = 5   // ít hơn số này thì tìm thêm trên Nominatim
        const val WIKI_WAIT_MS = 4_000L   // chờ ảnh Wikipedia tối đa 4 giây
        const val CACHE_TTL_MS = 30 * 60 * 1000L     // giữ kết quả 30 phút
        const val NOMINATIM_GAP_MS = 1100L
        val OVERPASS_SERVERS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        )

        private fun res(name: String) = "android.resource://com.travelgo.app/drawable/$name"

        /** Thành phố nổi bật cho Trang chủ (cố định, ảnh có sẵn trong app). */
        val featured = listOf(
            // score = 5.0: đây là các điểm đến nổi bật do nhóm chọn, không phải điểm đánh giá.
            Place("c1", "Đà Nẵng", "thanh_pho", "Miền Trung", 16.0544, 108.2022, 5.0, 0, res("img_da_nang")),
            Place("c2", "Nha Trang", "bien", "Khánh Hòa", 12.2388, 109.1967, 5.0, 0, res("img_nha_trang")),
            Place("c3", "Hội An", "van_hoa", "Quảng Nam", 15.8801, 108.3380, 5.0, 0, res("img_hoi_an")),
        )
    }
}
