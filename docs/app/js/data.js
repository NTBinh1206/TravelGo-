// Dữ liệu địa điểm và quán ăn, chép cách lọc từ OsmPlaceRepository.kt, PlaceDataset.kt, FoodPlaces.kt.
// Bộ dữ liệu là đúng hai file .tsv của bản Android (docs/app/data), nên hai bản ra cùng kết quả.
import { distanceKm, plain, estimateStayMinutes } from "./geo.js";

const NOT_A_SIGHT = /\b(salon|hair|karaoke|massage|nails?|cong ty|cua hang|nha nghi)\b/;
export const NEARBY_RADIUS_KM = 25;
const MAX_NEARBY = 60;
const MIN_WORTHY_SCORE = 3;
const MIN_WORTHY_COUNT = 20;
const MAX_SEARCH = 20;
const MIN_LOCAL_RESULTS = 5;
/**
 * Tìm quán trong 10 km, gần trước, lấy 60 quán. Ở trung tâm 60 quán gần nhất chỉ trong vài trăm mét,
 * còn vùng ven như Hóc Môn (OpenStreetMap ít quán, 2 km có thể không có quán nào) vẫn ra quán.
 */
export const FOOD_RADIUS_KM = 10;
const MAX_FOOD = 60;

/** Thành phố nổi bật ở Trang chủ, giống bản Android. */
export const FEATURED = [
  { id: "c1", name: "Đà Nẵng", category: "thanh_pho", address: "Miền Trung", lat: 16.0544, lng: 108.2022, score: 5, imageUrl: "img/da_nang.jpg" },
  { id: "c2", name: "Nha Trang", category: "bien", address: "Khánh Hòa", lat: 12.2388, lng: 109.1967, score: 5, imageUrl: "img/nha_trang.jpg" },
  { id: "c3", name: "Hội An", category: "van_hoa", address: "Quảng Nam", lat: 15.8801, lng: 108.338, score: 5, imageUrl: "img/hoi_an.jpg" },
];

let places = null; // điểm du lịch + thành phố
let foods = null; // quán ăn uống
const byId = new Map();

function splitTsv(text) {
  return text.split("\n").slice(1).map((l) => l.replace(/\r$/, "").split("\t").map((c) => c.trim().replace(/^"(.*)"$/, "$1")));
}

/** Đọc places_vn.tsv: id, name, category, lat, lng, score, tagline, address, imageUrl, wikipedia, isTown. */
export async function loadPlaces() {
  if (places) return places;
  const text = await (await fetch("data/places_vn.tsv")).text();
  places = [];
  for (const c of splitTsv(text)) {
    if (c.length < 11) continue;
    const lat = parseFloat(c[3]);
    const lng = parseFloat(c[4]);
    if (Number.isNaN(lat) || Number.isNaN(lng)) continue;
    const plainName = plain(c[1]);
    if (NOT_A_SIGHT.test(plainName)) continue;
    const p = {
      id: c[0],
      name: c[1],
      category: c[2],
      lat,
      lng,
      score: parseFloat(c[5]) || 3,
      tagline: c[6],
      address: c[7],
      imageUrl: c[8],
      wikipedia: c[9],
      isTown: c[10] === "1",
      plainName,
    };
    p.stayMinutes = estimateStayMinutes(p.name, p.category);
    p.stayMinutes = estimateStayMinutes(p.name, p.category);
    places.push(p);
    byId.set(p.id, p);
  }
  FEATURED.forEach((f) => byId.set(f.id, { ...f, stayMinutes: 180, tagline: "Điểm đến nổi bật" }));
  return places;
}

/**
 * Địa chỉ bị bọc ngoặc kép một phần và thừa dấu phẩy khi xuất file:
 * "44, 1st floor" Lý Tự Trọng -> 44, 1st floor Lý Tự Trọng; "Hẻm 635 đường 30/4,, ,", Q. Ninh Kiều -> Hẻm 635 đường 30/4, Q. Ninh Kiều.
 */
export function cleanAddress(raw) {
  return (raw || "").replace(/"/g, "").split(",").map((s) => s.trim()).filter(Boolean).join(", ");
}

/** Một quán từ thẻ OSM (file food_vn.tsv hoặc Overpass). Không phải quán, hoặc quán đã đóng, thì trả về null. */
function makeFood(id, name, tags, lat, lng, address) {
  const category = foodCategory(tags);
  if (!category) return null;
  const f = {
    id,
    name,
    category,
    lat,
    lng,
    address,
    tagline: foodTagline(tags),
    score: 3,
    imageUrl: "",
    isFood: true,
  };
  f.dish = dishOf(f.name, f.tagline, category);
  f.words = wordsOf(`${f.name} ${f.tagline}`);
  f.plainWords = f.words.map(plain);
  f.stayMinutes = estimateStayMinutes(f.name, category);
  byId.set(f.id, f);
  return f;
}

/** Đọc food_vn.tsv: id, name, amenity, cuisine, address, lat, lng. Quán đã đóng hoặc không phải quán thì bỏ. */
export async function loadFoods() {
  if (foods) return foods;
  const text = await (await fetch("data/food_vn.tsv")).text();
  foods = [];
  for (const c of splitTsv(text)) {
    if (c.length < 7 || !c[0] || !c[1]) continue;
    const lat = parseFloat(c[5]);
    const lng = parseFloat(c[6]);
    if (Number.isNaN(lat) || Number.isNaN(lng)) continue;
    const tags = { name: c[1], amenity: c[2] };
    if (c[3]) tags.cuisine = c[3];
    const f = makeFood(c[0], c[1], tags, lat, lng, cleanAddress(c[4]));
    if (f) foods.push(f);
  }
  return foods;
}

// File food_vn.tsv chỉ phủ quanh trung tâm 34 tỉnh thành (TP.HCM, Hà Nội khoảng 13 km, nơi khác khoảng 8 km).
// Ngoài vùng đó (ví dụ Hóc Môn, Củ Chi) thì hỏi Overpass như bản Android, cùng câu hỏi trong FoodPlaces.kt.
const OVERPASS_SERVERS = [
  "https://overpass-api.de/api/interpreter",
  "https://overpass.kumi.systems/api/interpreter",
  "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
];
const OVERPASS_TIMEOUT_MS = 20000;
const onlineFood = new Map(); // "lat,lng" làm tròn khoảng 1 km -> Promise danh sách quán

function addressOf(tags) {
  const street = [tags["addr:housenumber"], tags["addr:street"]].filter(Boolean).join(" ");
  const area = tags["addr:district"] || tags["addr:subdistrict"] || tags["addr:city"];
  return [...new Set([street, area].filter(Boolean))].join(", ");
}

/** Đọc kết quả Overpass thành danh sách quán (bỏ trùng, bỏ thứ không phải quán). */
export function parseOverpassFood(json) {
  const out = [];
  const seen = new Set();
  for (const e of json.elements || []) {
    const tags = e.tags;
    const name = tags && (tags["name:vi"] || tags.name);
    if (!name) continue;
    const lat = e.center ? e.center.lat : e.lat;
    const lng = e.center ? e.center.lon : e.lon;
    if (typeof lat !== "number" || typeof lng !== "number") continue;
    const id = `${{ node: "n", way: "w" }[e.type] || "r"}${e.id}`;
    if (seen.has(id)) continue;
    seen.add(id);
    const f = makeFood(id, name, { ...tags, name }, lat, lng, addressOf(tags));
    if (f) out.push(f);
  }
  return out;
}

async function fetchOverpassFood(center) {
  const q =
    "[out:json][timeout:25];" +
    `nwr["amenity"~"^(restaurant|fast_food|food_court|cafe|ice_cream)$"]["name"]` +
    `(around:${FOOD_RADIUS_KM * 1000},${center.lat},${center.lng});out center tags 1000;`;
  let last = null;
  for (const url of OVERPASS_SERVERS) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), OVERPASS_TIMEOUT_MS);
    try {
      const res = await fetch(url, { method: "POST", body: new URLSearchParams({ data: q }), signal: ctrl.signal });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return parseOverpassFood(await res.json());
    } catch (e) {
      last = e; // máy chủ này lỗi thì thử máy dự phòng
    } finally {
      clearTimeout(timer);
    }
  }
  throw last || new Error("Overpass lỗi");
}

/** Quán quanh [center] hỏi qua mạng. Cùng một chỗ thì dùng chung một lần hỏi; lỗi thì lần sau hỏi lại. */
function foodsOnline(center) {
  const key = `${center.lat.toFixed(2)},${center.lng.toFixed(2)}`;
  if (!onlineFood.has(key)) {
    onlineFood.set(
      key,
      fetchOverpassFood(center).catch((e) => {
        onlineFood.delete(key);
        throw e;
      }),
    );
  }
  return onlineFood.get(key);
}

export function placeById(id) {
  return byId.get(id) || null;
}

export async function ensureLoaded(withFood = false) {
  await loadPlaces();
  if (withFood) await loadFoods();
}

/** Gần bạn: điểm trong 25 km, bỏ điểm trùng (cùng tên, cách < 300 m), ưu tiên điểm nổi bật, tối đa 60. */
export async function nearbyPlaces(center, radiusKm = NEARBY_RADIUS_KM) {
  const all = await loadPlaces();
  const raw = all
    .filter((p) => !p.isTown && distanceKm(p, center) <= radiusKm)
    .sort((a, b) => b.score - a.score);
  const kept = [];
  for (const p of raw) {
    const dup = kept.some((k) => k.name.toLowerCase() === p.name.toLowerCase() && distanceKm(k, p) < 0.3);
    if (!dup) kept.push(p);
  }
  const worthy = kept.filter((p) => p.score >= MIN_WORTHY_SCORE);
  return (worthy.length >= MIN_WORTHY_COUNT ? worthy : kept).slice(0, MAX_NEARBY);
}

/** Tách chữ thường, giữ dấu: "Phở Hùng · Món Việt" → ["phở", "hùng", "món", "việt"]. */
function wordsOf(s) {
  return (s || "").toLowerCase().normalize("NFC").split(/[^\p{L}\p{N}]+/u).filter(Boolean);
}

/**
 * Mức khớp của quán với chữ gõ vào (tên quán, loại món): 0 = không khớp, 1 = mọi chữ khớp phần đầu một từ
 * (đang gõ dở "ca ph"), 2 = mọi chữ trùng trọn một từ. Chữ gõ có dấu thì so có dấu ("phở" không ra "phố"),
 * gõ không dấu thì so bỏ dấu ("pho" ra cả "phở"). Trống thì khớp hết.
 */
export function foodMatch(f, query) {
  const qs = wordsOf(query);
  if (!qs.length) return 2;
  const accented = f.words ?? wordsOf(`${f.name} ${f.tagline}`);
  const bare = f.plainWords ?? accented.map(plain);
  let level = 2;
  for (const q of qs) {
    const list = plain(q) !== q ? accented : bare;
    if (list.includes(q)) continue;
    if (!list.some((w) => w.startsWith(q))) return 0;
    level = 1;
  }
  return level;
}

export const foodMatches = (f, query) => foodMatch(f, query) > 0;

/**
 * Quán trong 10 km, gần trước. [query] lọc theo tên quán, món ("phở", "ca phe");
 * [kind] là "quan_an" hoặc "quan_nuoc" (null = tất cả). Lọc trên mọi quán trong 10 km rồi mới lấy 60.
 */
export async function foodNear(center, { query = "", kind = null } = {}) {
  const { pool, km } = await foodPool(center);
  const matched = pool
    .filter((f) => !kind || f.category === kind)
    .map((f) => ({ f, level: foodMatch(f, query), km: distanceKm(f, center) }))
    .filter((x) => x.level > 0)
    .sort((a, b) => b.level - a.level || a.km - b.km); // trùng trọn chữ trước, rồi gần trước
  const list = matched.slice(0, MAX_FOOD).map((x) => x.f);
  list.radiusKm = km; // màn hình ghi "trong 10 km"
  list.total = matched.length; // số quán khớp trước khi lấy 60 quán đầu
  return list;
}

/** Mọi quán trong 10 km: lấy từ file food_vn.tsv (không cần mạng), file không có quán nào thì hỏi Overpass. */
async function foodPool(center) {
  const all = await loadFoods();
  const km = FOOD_RADIUS_KM;
  const dLat = km / 111;
  const dLng = km / (111 * Math.max(0.1, Math.cos((center.lat * Math.PI) / 180)));
  const within = (list) =>
    list.filter((f) => Math.abs(f.lat - center.lat) <= dLat && Math.abs(f.lng - center.lng) <= dLng && distanceKm(f, center) <= km);
  let pool = within(all);
  // Cần mạng; lỗi thì màn hình hiện "Thử lại".
  if (!pool.length) pool = within(await foodsOnline(center));
  return { pool, km };
}

/** Tìm không dấu trong bộ dữ liệu; ít hơn 5 kết quả thì hỏi thêm Nominatim (OpenStreetMap). */
export async function searchPlaces(query, me) {
  const q = plain(query);
  if (q.length < 2) return [];
  const words = q.split(/\s+/).filter(Boolean);
  const all = await loadPlaces();
  const rank = (p) => distanceKm(p, me) / 50 + (5 - p.score);
  const local = all
    .filter((p) => words.every((w) => p.plainName.includes(w)))
    .sort(
      (a, b) =>
        (b.plainName === q) - (a.plainName === q) ||
        b.plainName.startsWith(q) - a.plainName.startsWith(q) ||
        b.isTown - a.isTown ||
        rank(a) - rank(b),
    )
    .slice(0, MAX_SEARCH);
  if (local.length >= MIN_LOCAL_RESULTS) return local;
  try {
    const online = await searchNominatim(query.trim(), me);
    const ids = new Set(local.map((p) => p.id));
    return [...local, ...online.filter((p) => !ids.has(p.id))];
  } catch (e) {
    if (!local.length) throw e;
    return local;
  }
}

async function searchNominatim(q, me) {
  const viewbox = [me.lng - 1, me.lat + 1, me.lng + 1, me.lat - 1].map((x) => x.toFixed(4)).join(",");
  const url =
    "https://nominatim.openstreetmap.org/search?format=jsonv2" +
    `&q=${encodeURIComponent(q)}&countrycodes=vn&accept-language=vi&addressdetails=1&limit=${MAX_SEARCH}` +
    `&viewbox=${viewbox}&bounded=0`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`Nominatim ${res.status}`);
  const list = await res.json();
  return list.map((o) => {
    const prefix = { node: "n", way: "w", relation: "r" }[o.osm_type] || "x";
    const a = o.address || {};
    const p = {
      id: `${prefix}${o.osm_id}`,
      name: o.name || (o.display_name || "").split(",")[0],
      category: guessCategory(o.category, o.type),
      lat: parseFloat(o.lat),
      lng: parseFloat(o.lon),
      score: 3,
      tagline: "",
      address: [a.city_district || a.suburb || a.county, a.city || a.state].filter(Boolean).join(", "),
      imageUrl: "",
      wikipedia: "",
    };
    p.stayMinutes = estimateStayMinutes(p.name, p.category);
    byId.set(p.id, p);
    return p;
  });
}

function guessCategory(cls, type) {
  if (type === "beach" || type === "bay" || type === "island") return "bien";
  if (type === "peak" || type === "volcano" || type === "cave_entrance") return "nui";
  if (cls === "place") return "thanh_pho";
  if (cls === "natural" || type === "park" || type === "waterfall" || type === "nature_reserve") return "thien_nhien";
  return "van_hoa";
}

// ---------------- Wikipedia ----------------

const wikiCache = new Map(); // id -> {imageUrl, description}

/** Ảnh + 3 câu giới thiệu từ Wikipedia cho các điểm có cột wikipedia. Gom 20 bài một lần gọi. */
export async function loadWiki(list) {
  const need = list.filter((p) => p.wikipedia && !wikiCache.has(p.id));
  const articles = need
    .map((p) => {
      const i = p.wikipedia.indexOf(":");
      return /^Q\d+$/.test(p.wikipedia) || i <= 0 ? null : { p, lang: p.wikipedia.slice(0, i), title: p.wikipedia.slice(i + 1) };
    })
    .filter(Boolean);
  const byLang = {};
  articles.forEach((a) => (byLang[a.lang] ||= []).push(a));
  const jobs = [];
  for (const [lang, items] of Object.entries(byLang)) {
    for (let k = 0; k < items.length; k += 20) jobs.push(queryWiki(lang, items.slice(k, k + 20)));
  }
  await Promise.allSettled(jobs);
  list.forEach((p) => {
    const w = wikiCache.get(p.id);
    if (w && !p.imageUrl && w.imageUrl) p.imageUrl = w.imageUrl;
  });
}

async function queryWiki(lang, items) {
  const url =
    `https://${lang}.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&origin=*` +
    "&prop=pageimages%7Cextracts&piprop=thumbnail&pithumbsize=500&exintro=1&explaintext=1&exsentences=3&exlimit=max&redirects=1" +
    `&titles=${encodeURIComponent(items.map((i) => i.title).join("|"))}`;
  const res = await fetch(url);
  if (!res.ok) return;
  const q = (await res.json()).query;
  if (!q) return;
  const renamed = {};
  [...(q.normalized || []), ...(q.redirects || [])].forEach((r) => (renamed[r.from] = r.to));
  const finalTitle = (t) => {
    let cur = t;
    for (let i = 0; i < 3 && renamed[cur]; i++) cur = renamed[cur];
    return cur;
  };
  const byTitle = {};
  (q.pages || []).forEach((pg) => {
    if (!pg.missing) byTitle[pg.title] = { imageUrl: pg.thumbnail?.source || "", description: (pg.extract || "").trim() };
  });
  items.forEach((i) => {
    const w = byTitle[finalTitle(i.title)];
    if (w) wikiCache.set(i.p.id, w);
  });
}

export function wikiOf(id) {
  return wikiCache.get(id) || null;
}

// ---------------- Quán ăn uống (FoodPlaces.kt) ----------------

const FOOD_AMENITIES = ["restaurant", "fast_food", "food_court"];
const DRINK_AMENITIES = ["cafe", "ice_cream"];
const DRINK_CUISINES = ["coffee_shop", "bubble_tea", "tea", "juice", "smoothie", "ice_cream"];
const CLOSED_HINTS = ["đã đóng cửa", "ngừng kinh doanh", "ngừng hoạt động", "tạm ngừng", "closed", "permanently closed"];
const TEA_HINTS = ["trà sữa", "milk tea", "milktea", "boba", "trà chanh", "trà trái cây"];
const COFFEE_HINTS = ["cà phê", "cafe", "café", "coffee", "caphe", "cf"];
const FOOD_WORDS = ["nhà hàng", "quán ăn", "ẩm thực", "restaurant", "food", "foods", "kitchen", "bistro", "buffet", "pasta", "sushi", "bếp", "món", "điểm tâm", "chay", "vegetarian", "vegan"];

const DISH_HINTS = [
  ["🧋", [...TEA_HINTS, "trà", "tea"], false],
  ["☕", COFFEE_HINTS, false],
  ["🍰", ["bánh ngọt", "bánh kem", "tiệm bánh", "bakery", "cake", "dessert", "tráng miệng", "chè"], false],
  ["🍨", ["kem", "ice cream", "gelato"], false],
  ["🍕", ["pizza", "món ý"], true],
  ["🍔", ["burger", "mcdonald's", "mcdonalds"], true],
  ["🍗", ["gà rán", "kfc", "lotteria", "jollibee", "popeyes", "texas chicken", "fried chicken"], true],
  ["🥗", ["chay", "vegetarian", "vegan"], false],
  ["🍲", ["lẩu", "nướng", "bbq", "hotpot", "nhậu", "bia"], true],
  ["🦐", ["hải sản", "seafood", "ốc"], true],
  ["🥖", ["bánh mì", "bánh bao", "sandwich"], true],
  ["🍜", ["phở", "bún", "mì", "miến", "hủ tiếu", "bánh canh", "noodle", "ramen", "udon"], true],
  ["🍚", ["cơm", "rice"], true],
];

const CUISINE_VI = {
  vietnamese: "Món Việt", pho: "Phở", noodle: "Bún, phở, mì", seafood: "Hải sản", rice: "Cơm", bbq: "Đồ nướng",
  barbecue: "Đồ nướng", hotpot: "Lẩu", vegetarian: "Món chay", vegan: "Món chay", sandwich: "Bánh mì",
  chicken: "Gà rán", fried_chicken: "Gà rán", burger: "Burger", pizza: "Pizza", japanese: "Món Nhật",
  sushi: "Sushi", korean: "Món Hàn", chinese: "Món Hoa", thai: "Món Thái", indian: "Món Ấn", italian: "Món Ý",
  french: "Món Pháp", steak_house: "Bò bít tết", coffee_shop: "Cà phê", bubble_tea: "Trà sữa", tea: "Trà",
  juice: "Nước ép", smoothie: "Sinh tố", ice_cream: "Kem", cake: "Bánh ngọt", dessert: "Tráng miệng", breakfast: "Ăn sáng",
};

/** Có chứa [word] như một từ riêng (không dính vào chữ khác). */
function hasWord(text, word) {
  let from = 0;
  for (;;) {
    const i = text.indexOf(word, from);
    if (i < 0) return false;
    const before = i === 0 || !/[\p{L}\p{N}]/u.test(text[i - 1]);
    const after = i + word.length >= text.length || !/[\p{L}\p{N}]/u.test(text[i + word.length]);
    if (before && after) return true;
    from = i + 1;
  }
}

/** Từ khoá viết có dấu: "phở" khác "phố". Tên gõ không dấu thì so bản bỏ dấu. */
function nameHas(text, words) {
  const accented = (text || "").normalize("NFC").toLowerCase();
  const noMarks = plain(text) === accented ? accented : null;
  return words.some((w) => hasWord(accented, w) || (noMarks != null && hasWord(noMarks, plain(w))));
}

const cuisines = (tags) => (tags.cuisine || "").split(/[;,]/).map((s) => s.trim().toLowerCase()).filter(Boolean);

function drinkKind(name) {
  if (nameHas(name, FOOD_WORDS) || DISH_HINTS.some(([, words, meal]) => meal && nameHas(name, words))) return null;
  if (nameHas(name, TEA_HINTS)) return "Tiệm trà sữa";
  if (nameHas(name, COFFEE_HINTS)) return "Quán cà phê";
  return null;
}

export function foodCategory(tags) {
  const a = tags.amenity;
  if (!FOOD_AMENITIES.includes(a) && !DRINK_AMENITIES.includes(a)) return null;
  if (nameHas(tags.name, CLOSED_HINTS)) return null;
  const cs = cuisines(tags);
  if (DRINK_AMENITIES.includes(a)) return "quan_nuoc";
  if (drinkKind(tags.name)) return "quan_nuoc";
  if (cs.length && cs.every((c) => DRINK_CUISINES.includes(c))) return "quan_nuoc";
  return "quan_an";
}

export function foodTagline(tags) {
  const byName = drinkKind(tags.name);
  const base =
    byName ||
    { cafe: "Quán cà phê", ice_cream: "Quán kem", fast_food: "Đồ ăn nhanh", food_court: "Khu ẩm thực" }[tags.amenity] ||
    "Quán ăn";
  const dishes = [...new Set(cuisines(tags).map((c) => CUISINE_VI[c]).filter(Boolean))]
    .filter((d) => !base.toLowerCase().includes(d.toLowerCase()))
    .slice(0, 2);
  return dishes.length ? `${base} · ${dishes.join(", ")}` : base;
}

export function dishOf(name, tagline, category) {
  const hit = DISH_HINTS.find(([, words]) => nameHas(name, words) || nameHas(tagline, words));
  if (hit) return hit[0];
  return category === "quan_nuoc" ? "🥤" : "🍽️";
}
