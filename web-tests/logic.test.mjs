// Unit test cho bản web (chạy: node --test web-tests). Các ca chép từ RouteFinderTest.kt, FoodPlacesTest.kt,
// VietnamAreaTest.kt của bản Android để chắc hai bản tính giống nhau.
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { findBestRoute, evaluateRoute, makeTable, START, parseTable, estimateTable, parsePath } from "../docs/app/js/route.js";
import { isInVietnam, plain, formatDuration, estimateStayMinutes, mapsRouteUrl } from "../docs/app/js/geo.js";

// data.js đọc file bằng fetch("data/..."): cho Node đọc thẳng từ docs/app/data.
// Overpass (hỏi quán ngoài vùng có sẵn): trả về [overpassReply], đếm số lần hỏi.
let overpassReply = { elements: [] };
let overpassCalls = 0;
globalThis.fetch = async (url) => {
  if (String(url).startsWith("https://overpass")) {
    overpassCalls++;
    return { ok: true, json: async () => overpassReply };
  }
  const text = await readFile(new URL(`../docs/app/${url}`, import.meta.url), "utf8");
  return { ok: true, text: async () => text, json: async () => JSON.parse(text) };
};
const data = await import("../docs/app/js/data.js");

const p = (id, lat, lng, score = 4.5) => ({ id, name: id, category: "thanh_pho", lat, lng, score, stayMinutes: 30 });
const start = { lat: 16.0, lng: 108.0 };

test("bảng đường bộ đổi thứ tự và cho số phút đường bộ", () => {
  const a = p("a", 16.0, 108.1);
  const b = p("b", 16.0, 108.2);
  const km = [[0, 30, 14], [30, 0, 12], [14, 12, 0]];
  const road = makeTable([START, "a", "b"], km, km.map((r) => r.map((x) => x * 2)), true);
  const r = findBestRoute(start, [a, b], "SHORTEST", road);
  assert.deepEqual(r.order.map((x) => x.id), ["b", "a"]);
  assert.equal(r.totalKm, 26);
  assert.deepEqual(r.legMinutes, [28, 24]);
  assert.equal(r.totalMinutes, 52);
  assert.equal(r.byRoad, true);
  const est = findBestRoute(start, [a, b], "SHORTEST");
  assert.deepEqual(est.order.map((x) => x.id), ["a", "b"]);
  assert.equal(est.byRoad, false);
});

test("bảng thiếu điểm thì quay về ước lượng", () => {
  const road = makeTable([START], [[0]], [[0]], true);
  const r = evaluateRoute(start, [p("a", 16.0, 108.1)], "SHORTEST", road);
  assert.equal(r.byRoad, false);
  assert.ok(r.totalKm > 0);
});

test("không có điểm thì kết quả rỗng", () => {
  const r = findBestRoute(start, [], "SHORTEST");
  assert.equal(r.order.length, 0);
  assert.equal(r.totalMinutes, 0);
});

test("ba điểm thẳng hàng đi theo thứ tự trên đường", () => {
  const r = findBestRoute(start, [p("c", 16, 108.3), p("a", 16, 108.1), p("b", 16, 108.2)], "SHORTEST");
  assert.deepEqual(r.order.map((x) => x.id), ["a", "b", "c"]);
});

test("khứ hồi dài hơn ngắn nhất", () => {
  const places = [p("a", 16, 108.1), p("b", 16, 108.2)];
  assert.ok(findBestRoute(start, places, "ROUND_TRIP").totalKm > findBestRoute(start, places, "SHORTEST").totalKm);
});

test("ưu tiên điểm hay đưa điểm nổi bật lên trước", () => {
  const low = p("low", 16, 108.1, 3);
  const high = p("high", 16, 108.11, 5);
  assert.equal(findBestRoute(start, [low, high], "SHORTEST").order[0].id, "low");
  assert.equal(findBestRoute(start, [low, high], "BEST_RATED").order[0].id, "high");
});

test("quá 5 điểm thì báo lỗi", () => {
  assert.throws(() => findBestRoute(start, [1, 2, 3, 4, 5, 6].map((i) => p(`p${i}`, 16, 108 + i / 100)), "SHORTEST"));
});

test("đọc bảng OSRM, ô null lấy từ ước lượng", () => {
  const places = [p("a", 16, 108.1)];
  const fb = estimateTable(start, places);
  const t = parseTable({ code: "Ok", distances: [[0, 12000], [null, 0]], durations: [[0, 600], [700, 0]] }, fb);
  assert.equal(t.km[0][1], 12);
  assert.equal(t.minutes[0][1], 10);
  assert.ok(Math.abs(t.km[1][0] - fb.km[1][0]) < 1e-9);
  assert.equal(parseTable({ code: "NoRoute" }, fb), null);
  assert.deepEqual(parsePath({ code: "Ok", routes: [{ geometry: { coordinates: [[108, 16], [108.1, 16.1]] } }] }), [[16, 108], [16.1, 108.1]]);
});

test("nhận biết vị trí ngoài Việt Nam", () => {
  [[21.0285, 105.8542], [10.227, 103.967], [8.683, 106.607], [16.5, 111.9], [8.645, 111.92]].forEach(([lat, lng]) =>
    assert.ok(isInVietnam({ lat, lng }), `${lat},${lng}`),
  );
  [[37.422, -122.0841], [11.56, 104.92], [17.97, 102.6], [13.75, 100.5], [22.82, 108.32]].forEach(([lat, lng]) =>
    assert.ok(!isInVietnam({ lat, lng }), `${lat},${lng}`),
  );
});

test("bỏ dấu, thời lượng, thời gian tham quan", () => {
  assert.equal(plain("Đà Lạt"), "da lat");
  assert.equal(formatDuration(0), "<1 phút");
  assert.equal(formatDuration(452), "7 giờ 32 phút");
  assert.equal(formatDuration(120), "2 giờ");
  assert.equal(estimateStayMinutes("Bảo tàng Quân khu 5", "van_hoa"), 90);
  assert.equal(estimateStayMinutes("Chùa Linh Ứng", "van_hoa"), 40);
});

test("link dẫn đường Google Maps qua các điểm", () => {
  const url = mapsRouteUrl(start, [p("a", 16, 108.1), p("b", 16, 108.2)], false);
  assert.ok(url.includes("destination=16,108.2"));
  assert.ok(url.includes("waypoints=16,108.1"));
});

test("phân loại quán và nhãn quán giống bản Android", () => {
  assert.equal(data.foodCategory({ amenity: "restaurant" }), "quan_an");
  assert.equal(data.foodCategory({ amenity: "fast_food", cuisine: "bubble_tea" }), "quan_nuoc");
  assert.equal(data.foodCategory({ amenity: "restaurant", name: "Cộng Coffee" }), "quan_nuoc");
  assert.equal(data.foodCategory({ amenity: "restaurant", name: "Cafeteria Lan" }), "quan_an");
  assert.equal(data.foodCategory({ amenity: "restaurant", name: "Phở Hùng" }), "quan_an");
  assert.equal(data.foodCategory({ amenity: "cafe", name: "Cafe Mộc (đã đóng cửa)" }), null);
  assert.equal(data.foodCategory({ amenity: "bank" }), null);
  assert.equal(data.foodTagline({ amenity: "restaurant", cuisine: "pho" }), "Quán ăn · Phở");
  assert.equal(data.foodTagline({ amenity: "restaurant", name: "TRÀ SỮA BOBA" }), "Tiệm trà sữa");
  assert.equal(data.foodTagline({ amenity: "cafe", cuisine: "coffee_shop" }), "Quán cà phê");
  assert.equal(data.dishOf("Phở Thìn", "Quán ăn", "quan_an"), "🍜");
  assert.equal(data.dishOf("Pho Hung", "Quán ăn", "quan_an"), "🍜");
  assert.equal(data.dishOf("Nhà hàng Phố Biển", "Quán ăn", "quan_an"), "🍽️");
  assert.equal(data.dishOf("Góc Phố", "", "quan_nuoc"), "🥤");
});

test("đọc bộ dữ liệu: gần Đà Nẵng có điểm, quán trong 2 km, tìm không dấu", async () => {
  const dn = { lat: 16.0544, lng: 108.2022 };
  const near = await data.nearbyPlaces(dn);
  assert.ok(near.length >= 20 && near.length <= 60, `nearby ${near.length}`);
  const food = await data.foodNear(dn);
  assert.ok(food.length > 0 && food.length <= 60, `food ${food.length}`);
  const found = await data.searchPlaces("da nang", dn);
  assert.equal(found[0].name, "Đà Nẵng");
});

test("Ăn uống: lọc quán theo tên, món (không dấu) và theo nhóm quán", async () => {
  const f = { name: "Phở Hùng", tagline: "Quán ăn · Món Việt" };
  assert.ok(data.foodMatches(f, "pho"));
  assert.ok(data.foodMatches(f, "Phở hùng"));
  assert.ok(data.foodMatches(f, "mon viet"));
  assert.ok(!data.foodMatches(f, "ca phe"));
  assert.ok(data.foodMatches(f, "  "));
  // có dấu thì so có dấu, chữ phải khớp đầu một từ, trùng trọn chữ được xếp trước
  const goc = { name: "Góc Phố", tagline: "Quán cà phê" };
  assert.equal(data.foodMatch(goc, "phở"), 0);
  assert.equal(data.foodMatch(goc, "pho"), 2);
  assert.equal(data.foodMatch(goc, "ca ph"), 1);
  assert.equal(data.foodMatch({ name: "Phòng trà Đồng Dao", tagline: "Quán nước" }, "ong"), 0);
  const hcm = { lat: 10.7769, lng: 106.7009 };
  const coffee = await data.foodNear(hcm, { query: "ca phe" });
  assert.ok(coffee.length > 0 && coffee.length <= 60, `coffee ${coffee.length}`);
  assert.ok(coffee.every((q) => data.foodMatches(q, "ca phe")));
  const drinks = await data.foodNear(hcm, { kind: "quan_nuoc" });
  assert.ok(drinks.length > 0 && drinks.every((q) => q.category === "quan_nuoc"));
  const eats = await data.foodNear(hcm, { kind: "quan_an" });
  assert.ok(eats.length > 0 && eats.every((q) => q.category === "quan_an"));
  assert.equal((await data.foodNear(hcm, { query: "zzzkhongcoquannay" })).length, 0);
  const pho = await data.foodNear(hcm, { query: "phở" });
  assert.ok(pho.length > 0 && pho.every((q) => /phở/i.test(`${q.name} ${q.tagline}`)), "phở chỉ ra quán phở");
});

test("Chọn vị trí: tìm được thành phố, tên tỉnh cũ và bỏ trùng", async () => {
  const { searchLocations } = await import("../docs/app/js/geo.js");
  const towns = (await data.loadPlaces()).filter((x) => x.isTown);
  const pt = searchLocations("phan thiet", towns);
  assert.equal(pt.towns[0].name, "Phan Thiết");
  assert.equal(pt.towns.filter((t) => t.name.includes("Phan Thiết")).length, 1, "Phường Phan Thiết gần đó bị gộp");
  const bt = searchLocations("Bình Thuận", towns);
  assert.deepEqual(bt.old.map((o) => o.now), ["Lâm Đồng"]);
  const ha = searchLocations("hoi an", towns);
  assert.ok(Math.abs(ha.towns[0].lat - 15.88) < 0.05, "Hội An (Đà Nẵng) đứng trước Hội An (An Giang)");
  assert.equal(searchLocations("Đà Nẵng", towns).provinces[0].name, "Đà Nẵng");
  assert.equal(searchLocations("da nang", towns).towns.length, 0, "không lặp lại tên tỉnh");
  assert.equal(searchLocations("", towns).provinces.length, 34);
});

test("ngoài vùng file quán (Hóc Môn): hỏi Overpass, trong vùng thì không", async () => {
  const hocMon = { lat: 10.90221, lng: 106.63652 }; // xã Đông Thạnh, cách trung tâm TP.HCM khoảng 14 km
  overpassReply = {
    elements: [
      { type: "node", id: 1, lat: 10.903, lon: 106.637, tags: { amenity: "restaurant", name: "Phở Hà", cuisine: "noodle" } },
      { type: "way", id: 2, center: { lat: 10.9, lon: 106.635 }, tags: { amenity: "cafe", name: "Cà phê Sân Vườn" } },
      { type: "node", id: 3, lat: 10.95, lon: 106.70, tags: { amenity: "cafe", name: "Quán xa quá" } },
      { type: "node", id: 4, lat: 10.902, lon: 106.636, tags: { amenity: "bank", name: "Ngân hàng" } },
    ],
  };
  overpassCalls = 0;
  const list = await data.foodNear(hocMon);
  assert.equal(overpassCalls, 1);
  assert.deepEqual(list.map((f) => f.id).sort(), ["n1", "w2"]); // bỏ quán ngoài 2 km và thứ không phải quán
  assert.equal((await data.foodNear(hocMon, { query: "pho" })).map((f) => f.id).join(), "n1");
  assert.equal(overpassCalls, 1, "cùng chỗ thì không hỏi lại");
  assert.equal(data.placeById("w2").category, "quan_nuoc");

  const q1 = { lat: 10.7769, lng: 106.7009 }; // trung tâm TP.HCM: có trong file
  assert.ok((await data.foodNear(q1)).length > 0);
  assert.equal(overpassCalls, 1, "trong vùng có sẵn thì không cần mạng");
});

test("tên xã, phường cho vị trí GPS từ Nominatim", async () => {
  const { wardName } = await import("../docs/app/js/store.js");
  // Hai câu trả lời thật của Nominatim reverse (zoom=16), chép ngày 4/12/2026.
  assert.equal(
    wardName({ road: "Đông Thạnh 4-1", neighbourhood: "Ấp 34", city_district: "Xã Đông Thạnh", city: "Thành phố Hồ Chí Minh" }),
    "Xã Đông Thạnh, TP.HCM",
  );
  assert.equal(
    wardName({ road: "QL.20", suburb: "Phường Xuân Hương - Đà Lạt", city: "Đà Lạt", state: "Tỉnh Lâm Đồng" }),
    "Phường Xuân Hương - Đà Lạt, Lâm Đồng",
  );
  assert.equal(wardName({ state: "Thành phố Đà Nẵng" }), "Đà Nẵng");
  assert.equal(wardName({}), "");
});
