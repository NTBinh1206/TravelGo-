// Vị trí, khoảng cách, tỉnh thành: chép từ bản Android (GeoPoint.kt, Provinces.kt) để hai bản tính giống nhau.

/** Khoảng cách đường chim bay giữa hai điểm (km), công thức Haversine. */
export function distanceKm(a, b) {
  const R = 6371;
  const toRad = (d) => (d * Math.PI) / 180;
  const dLat = toRad(b.lat - a.lat);
  const dLng = toRad(b.lng - a.lng);
  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(a.lat)) * Math.cos(toRad(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

/** Viết thường, bỏ dấu, "đ" thành "d": "Đà Lạt" -> "da lat". */
export function plain(s) {
  return (s || "")
    .normalize("NFD")
    .replace(/\p{M}+/gu, "")
    .replace(/đ/g, "d")
    .replace(/Đ/g, "D")
    .toLowerCase()
    .trim();
}

/** 1,234 km -> "1,2 km"; 0,35 km -> "350 m". */
export function formatKm(km) {
  if (km == null || Number.isNaN(km)) return "";
  if (km < 1) return `${Math.max(10, Math.round((km * 1000) / 10) * 10)} m`;
  return `${km.toFixed(1).replace(".", ",")} km`;
}

/** 0 -> "<1 phút", 45 -> "45 phút", 452 -> "7 giờ 32 phút", 120 -> "2 giờ". */
export function formatDuration(minutes) {
  if (minutes < 1) return "<1 phút";
  if (minutes < 60) return `${minutes} phút`;
  if (minutes % 60 === 0) return `${minutes / 60} giờ`;
  return `${Math.floor(minutes / 60)} giờ ${minutes % 60} phút`;
}

/** 34 tỉnh thành sau sáp nhập 2025, toạ độ trung tâm. Dùng cho màn Chọn vị trí. */
export const PROVINCES = [
  ["Hà Nội", 21.0285, 105.8542],
  ["TP. Hồ Chí Minh", 10.7769, 106.7009],
  ["Đà Nẵng", 16.0544, 108.2022],
  ["Huế", 16.4637, 107.5909],
  ["Khánh Hòa", 12.2388, 109.1967],
  ["Lâm Đồng", 11.9404, 108.4583],
  ["Quảng Ninh", 20.959, 107.0448],
  ["Hải Phòng", 20.8449, 106.6881],
  ["Cần Thơ", 10.0452, 105.7469],
  ["An Giang", 10.0125, 105.0809],
  ["Bắc Ninh", 21.2731, 106.1946],
  ["Cà Mau", 9.1769, 105.1524],
  ["Cao Bằng", 22.6657, 106.2577],
  ["Đắk Lắk", 12.6667, 108.05],
  ["Điện Biên", 21.386, 103.023],
  ["Đồng Nai", 10.9574, 106.8427],
  ["Đồng Tháp", 10.36, 106.36],
  ["Gia Lai", 13.782, 109.2196],
  ["Hà Tĩnh", 18.3428, 105.9057],
  ["Hưng Yên", 20.4463, 106.3366],
  ["Lai Châu", 22.3964, 103.4582],
  ["Lạng Sơn", 21.8537, 106.7615],
  ["Lào Cai", 21.7229, 104.9113],
  ["Nghệ An", 18.6796, 105.6813],
  ["Ninh Bình", 20.2506, 105.9745],
  ["Phú Thọ", 21.3227, 105.402],
  ["Quảng Ngãi", 15.1214, 108.8044],
  ["Quảng Trị", 17.4689, 106.6223],
  ["Sơn La", 21.327, 103.9141],
  ["Tây Ninh", 10.5359, 106.4137],
  ["Thái Nguyên", 21.5942, 105.8482],
  ["Thanh Hóa", 19.8067, 105.7852],
  ["Tuyên Quang", 21.8236, 105.214],
  ["Vĩnh Long", 10.2537, 105.9722],
].map(([name, lat, lng]) => ({ name, lat, lng }));

/** Điểm xa trung tâm tỉnh nhưng vẫn thuộc Việt Nam (đảo xa, cực Bắc), tính bán kính nhỏ. */
const FAR_POINTS = [
  { lat: 10.227, lng: 103.967 }, // Phú Quốc
  { lat: 8.683, lng: 106.607 }, // Côn Đảo
  { lat: 23.363, lng: 105.317 }, // Lũng Cú
];

/** Giống GeoPoint.isInVietnam() bên Android: dưới 150 km tới một tỉnh, gần đảo xa, hoặc Hoàng Sa, Trường Sa. */
export function isInVietnam(p) {
  if (!p) return true;
  const hoangSa = p.lat >= 15.5 && p.lat <= 17.5 && p.lng >= 110.8 && p.lng <= 113.0;
  const truongSa = p.lat >= 6.0 && p.lat <= 12.0 && p.lng >= 111.0 && p.lng <= 117.5;
  if (hoangSa || truongSa) return true;
  return (
    PROVINCES.some((c) => distanceKm(p, c) <= 150) ||
    FAR_POINTS.some((c) => distanceKm(p, c) <= 60)
  );
}

/** Tỉnh gần nhất, để đặt tên cho vị trí GPS ("Gần Đà Nẵng"). */
/**
 * Tỉnh cũ trước khi sáp nhập (Nghị quyết 202/2025/QH15): tên cũ, tỉnh mới, toạ độ tỉnh lỵ cũ.
 * Người dùng hay gõ tên cũ (Bình Thuận, Quảng Nam, Vũng Tàu...), nên màn Chọn vị trí vẫn tìm ra.
 */
export const OLD_PROVINCES = [
  ["Hà Giang", "Tuyên Quang", 22.8156, 104.9818],
  ["Yên Bái", "Lào Cai", 21.7227, 104.9113],
  ["Bắc Kạn", "Thái Nguyên", 22.139, 105.8309],
  ["Vĩnh Phúc", "Phú Thọ", 21.3084, 105.5935],
  ["Hòa Bình", "Phú Thọ", 20.8213, 105.3429],
  ["Bắc Giang", "Bắc Ninh", 21.2804, 106.2143],
  ["Thái Bình", "Hưng Yên", 20.4751, 106.3128],
  ["Hải Dương", "Hải Phòng", 20.938, 106.3351],
  ["Hà Nam", "Ninh Bình", 20.5377, 105.9347],
  ["Nam Định", "Ninh Bình", 20.423, 106.1726],
  ["Quảng Bình", "Quảng Trị", 17.4599, 106.6122],
  ["Quảng Nam", "Đà Nẵng", 15.5638, 108.4822],
  ["Kon Tum", "Quảng Ngãi", 14.3458, 108.0041],
  ["Bình Định", "Gia Lai", 13.7763, 109.2236],
  ["Ninh Thuận", "Khánh Hòa", 11.5679, 108.9894],
  ["Đắk Nông", "Lâm Đồng", 12.0111, 107.7116],
  ["Bình Thuận", "Lâm Đồng", 10.9296, 108.1044],
  ["Phú Yên", "Đắk Lắk", 13.0846, 109.2996],
  ["Bình Dương", "TP. Hồ Chí Minh", 10.9809, 106.6537],
  ["Bà Rịa - Vũng Tàu", "TP. Hồ Chí Minh", 10.3479, 107.0745],
  ["Bình Phước", "Đồng Nai", 11.5349, 106.8832],
  ["Long An", "Tây Ninh", 10.5373, 106.4086],
  ["Sóc Trăng", "Cần Thơ", 9.6027, 105.9733],
  ["Hậu Giang", "Cần Thơ", 9.7841, 105.4677],
  ["Bến Tre", "Vĩnh Long", 10.2361, 106.3764],
  ["Trà Vinh", "Vĩnh Long", 9.9377, 106.34],
  ["Tiền Giang", "Đồng Tháp", 10.3585, 106.3643],
  ["Bạc Liêu", "Cà Mau", 9.2855, 105.7239],
  ["Kiên Giang", "An Giang", 10.0107, 105.0833],
].map(([name, now, lat, lng]) => ({ name, now, lat, lng }));

const TOWN_PREFIX = /^(thanh pho|tp\.?|thi xa|thi tran|phuong|xa)\s+/;

/**
 * Tìm vị trí cho màn Chọn vị trí: 34 tỉnh thành, tên tỉnh cũ và thành phố, thị xã trong bộ dữ liệu.
 * [towns]: các dòng isTown của places_vn.tsv ({name, lat, lng, score, tagline}). Trả về {provinces, old, towns}.
 * Trùng tên (Hội An ở Đà Nẵng và ở An Giang) thì nơi có độ nổi bật cao hơn lên trước.
 */
export function searchLocations(query, towns = [], maxTowns = 8) {
  const q = plain(query).replace(TOWN_PREFIX, "");
  const provinces = q ? PROVINCES.filter((p) => plain(p.name).includes(q)) : PROVINCES;
  if (q.length < 2) return { provinces, old: [], towns: [] };
  const old = OLD_PROVINCES.filter((o) => plain(o.name).includes(q));
  const taken = [...provinces, ...old];
  const scored = [];
  for (const t of towns) {
    const full = plain(t.name);
    const bare = full.replace(TOWN_PREFIX, "");
    const rank = bare === q ? 0 : bare.startsWith(q) ? 1 : full.includes(q) ? 2 : -1;
    if (rank < 0) continue;
    scored.push({ t, rank, bare, isWard: bare !== full });
  }
  scored.sort((a, b) => a.rank - b.rank || a.isWard - b.isWard || (b.t.score || 0) - (a.t.score || 0) || a.t.name.length - b.t.name.length);
  const out = [];
  for (const { t, bare } of scored) {
    // bỏ trùng: cùng tên (bỏ chữ Phường, Xã) và cách nhau dưới 10 km, hoặc trùng chính tỉnh vừa liệt kê
    const dup = [...taken, ...out].some((o) => plain(o.name).replace(TOWN_PREFIX, "") === bare && distanceKm(o, t) < 10);
    if (dup) continue;
    out.push({ name: t.name, lat: t.lat, lng: t.lng, tagline: t.tagline || "Thành phố" });
    if (out.length >= maxTowns) break;
  }
  return { provinces, old, towns: out };
}

export function nearestProvince(p) {
  let best = null;
  let bestKm = Infinity;
  for (const c of PROVINCES) {
    const d = distanceKm(p, c);
    if (d < bestKm) {
      best = c;
      bestKm = d;
    }
  }
  return best;
}

/** Thời gian tham quan ước lượng (phút), chép từ StayTime.kt. */
const KEYWORD_STAY = [
  [["vinwonders", "safari", "vui choi", "cong vien nuoc"], 360],
  [["resort", "khu du lich"], 240],
  [["dao", "vinh"], 180],
  [["bao tang"], 90],
  [["thac", "hang", "suoi"], 90],
  [["cho"], 60],
  [["chua", "den", "dinh", "nha tho", "thanh duong"], 40],
  [["cong vien", "vuon hoa", "pho di bo"], 40],
  [["nha hat"], 30],
  [["cau", "quang truong"], 30],
];
const CATEGORY_STAY = { bien: 90, nui: 120, van_hoa: 60, thanh_pho: 45, thien_nhien: 120 };

export function estimateStayMinutes(name, category) {
  if (category === "quan_nuoc") return 30;
  if (category === "quan_an") return 45;
  const text = ` ${plain(name)} `;
  for (const [words, minutes] of KEYWORD_STAY) {
    if (words.some((w) => text.includes(` ${w} `))) return minutes;
  }
  return CATEGORY_STAY[category] ?? 60;
}

export const CATEGORY_LABEL = {
  bien: "Biển",
  nui: "Núi",
  van_hoa: "Văn hóa",
  thanh_pho: "Thành phố",
  thien_nhien: "Thiên nhiên",
  quan_an: "Quán ăn",
  quan_nuoc: "Quán nước",
};

export const CATEGORY_COLOR = {
  bien: "#1A73F0",
  nui: "#3F7D4E",
  thien_nhien: "#2E9E5B",
  van_hoa: "#B0602A",
  thanh_pho: "#5B5FC7",
  quan_an: "#D9822B",
  quan_nuoc: "#8A5A44",
};

export function categoryLabel(c) {
  return CATEGORY_LABEL[c] || "Khác";
}

/** Liên kết Google Maps: tìm đúng nơi (tên + địa chỉ), chỉ đường, dẫn đường qua nhiều điểm. */
export function mapsSearchUrl(place) {
  const q = [place.name, place.address].filter(Boolean).join(", ");
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(q)}`;
}

export function mapsDirectionsUrl(place, from) {
  const origin = from ? `&origin=${from.lat},${from.lng}` : "";
  return `https://www.google.com/maps/dir/?api=1${origin}&destination=${place.lat},${place.lng}&travelmode=driving`;
}

export function mapsRouteUrl(start, order, roundTrip) {
  if (!order.length) return "";
  const destination = roundTrip ? start : order[order.length - 1];
  const via = (roundTrip ? order : order.slice(0, -1)).map((p) => `${p.lat},${p.lng}`).join("%7C");
  return (
    "https://www.google.com/maps/dir/?api=1" +
    `&origin=${start.lat},${start.lng}` +
    `&destination=${destination.lat},${destination.lng}` +
    (via ? `&waypoints=${via}` : "") +
    "&travelmode=driving"
  );
}
