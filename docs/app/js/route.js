// Thuật toán lộ trình, chép từ RouteFinder.kt và Osrm.kt (phần 3 của Tín) để kết quả giống bản Android.
import { distanceKm } from "./geo.js";

const ROAD_FACTOR = 1.3; // ước lượng đường bộ từ đường chim bay
const AVG_SPEED_KMH = 28; // tốc độ trung bình nội thành
export const MAX_PLACES = 5; // 5! = 120 thứ tự, duyệt hết vẫn tức thì
const SCORE_WEIGHT_KM = 3; // 1 bậc "nổi bật" đáng giá bao nhiêu km
export const START = "#start";
export const OSRM_BASE = "https://router.project-osrm.org";

export const MODES = {
  SHORTEST: "Ngắn nhất",
  BEST_RATED: "Ưu tiên điểm hay",
  ROUND_TRIP: "Khứ hồi",
};

/** Bảng km, phút giữa mọi cặp điểm; ids[0] là START. byRoad = số liệu đường bộ thật (OSRM). */
export function makeTable(ids, km, minutes, byRoad) {
  const index = new Map(ids.map((id, i) => [id, i]));
  return {
    ids,
    km,
    minutes,
    byRoad,
    indexOf: (id) => (index.has(id) ? index.get(id) : -1),
    covers: (places) => places.every((p) => index.has(p.id)),
  };
}

/** Bảng ước lượng: km = chim bay × 1,3, phút = km / 28 km/h. */
export function estimateTable(start, places) {
  const pts = [start, ...places];
  const km = pts.map((a) => pts.map((b) => distanceKm(a, b) * ROAD_FACTOR));
  const minutes = km.map((row) => row.map((k) => (k / AVG_SPEED_KMH) * 60));
  return makeTable([START, ...places.map((p) => p.id)], km, minutes, false);
}

function permutations(items) {
  if (items.length <= 1) return [items];
  return items.flatMap((x) => permutations(items.filter((y) => y !== x)).map((rest) => [x, ...rest]));
}

/** Duyệt mọi thứ tự, chọn thứ tự có chi phí nhỏ nhất theo chế độ. */
export function findBestRoute(start, places, mode, table) {
  if (places.length > MAX_PLACES) throw new Error(`Tối đa ${MAX_PLACES} điểm`);
  const t = table && table.covers(places) ? table : estimateTable(start, places);
  if (!places.length) return evaluateRoute(start, places, mode, t);
  const idx = places.map((p) => t.indexOf(p.id));
  const m = t.km;
  const pathKm = (order) => {
    let km = 0;
    let prev = 0;
    for (const i of order) {
      km += m[prev][idx[i]];
      prev = idx[i];
    }
    return km;
  };
  const cost = (order) => {
    if (mode === "ROUND_TRIP") return pathKm(order) + m[idx[order[order.length - 1]]][0];
    if (mode === "BEST_RATED") {
      // Điểm nổi bật đi càng sớm càng được thưởng (trừ vào chi phí).
      const bonus = order.reduce((s, i, pos) => s + places[i].score * (order.length - pos), 0);
      return pathKm(order) - SCORE_WEIGHT_KM * bonus;
    }
    return pathKm(order);
  };
  let best = null;
  let bestCost = Infinity;
  for (const order of permutations(places.map((_, i) => i))) {
    const c = cost(order);
    if (c < bestCost) {
      bestCost = c;
      best = order;
    }
  }
  return evaluateRoute(start, best.map((i) => places[i]), mode, t);
}

/** Km, phút cho một thứ tự CHO TRƯỚC (khi người dùng tự đổi thứ tự). */
export function evaluateRoute(start, ordered, mode, table) {
  const t = table && table.covers(ordered) ? table : estimateTable(start, ordered);
  const legKm = [];
  const legMin = [];
  let prev = 0;
  for (const p of ordered) {
    const i = t.indexOf(p.id);
    legKm.push(t.km[prev][i]);
    legMin.push(t.minutes[prev][i]);
    prev = i;
  }
  const roundTrip = mode === "ROUND_TRIP" && ordered.length > 0;
  const backKm = roundTrip ? t.km[prev][0] : 0;
  const backMin = roundTrip ? t.minutes[prev][0] : 0;
  const sum = (a) => a.reduce((s, x) => s + x, 0);
  return {
    order: ordered,
    legKm,
    legMinutes: legMin.map(Math.round),
    totalKm: sum(legKm) + backKm,
    totalMinutes: Math.round(sum(legMin) + backMin),
    returnKm: backKm,
    returnMinutes: Math.round(backMin),
    byRoad: t.byRoad,
  };
}

// ---------------- OSRM ----------------

const coords = (points) => points.map((p) => `${p.lng.toFixed(6)},${p.lat.toFixed(6)}`).join(";");

export function tableUrl(points, base = OSRM_BASE) {
  return `${base}/table/v1/driving/${coords(points)}?annotations=distance,duration`;
}

export function routeUrl(points, base = OSRM_BASE) {
  return `${base}/route/v1/driving/${coords(points)}?overview=full&geometries=geojson&steps=false`;
}

/** Đọc kết quả table. Ô OSRM không tìm được đường thì lấy từ bảng ước lượng. Lỗi thì trả null. */
export function parseTable(json, fallback) {
  if (!json || json.code !== "Ok") return null;
  const n = fallback.ids.length;
  const dist = json.distances;
  const dur = json.durations;
  if (!dist || !dur || dist.length !== n || dur.length !== n) return null;
  const cell = (rows, i, j) => {
    const v = rows[i]?.[j];
    return typeof v === "number" && v >= 0 ? v : null;
  };
  const km = fallback.km.map((row, i) => row.map((f, j) => (cell(dist, i, j) ?? f * 1000) / 1000));
  const minutes = fallback.minutes.map((row, i) => row.map((f, j) => (cell(dur, i, j) ?? f * 60) / 60));
  return makeTable(fallback.ids, km, minutes, true);
}

/** Đường đi theo phố: [[lat, lng], ...] để vẽ lên bản đồ. */
export function parsePath(json) {
  const c = json?.code === "Ok" ? json.routes?.[0]?.geometry?.coordinates : null;
  if (!c || c.length < 2) return null;
  return c.map(([lng, lat]) => [lat, lng]);
}

async function getJson(url, timeoutMs = 10000) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const res = await fetch(url, { signal: ctrl.signal });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

/**
 * Quãng đường bộ (km) từ vị trí xuất phát tới điểm [id], cho màn Chi tiết.
 * null nếu bảng chỉ là ước lượng (mất mạng / OSRM lỗi) hoặc không có điểm đó.
 */
export function roadKmTo(table, id) {
  if (!table?.byRoad) return null;
  const from = table.indexOf(START);
  const to = table.indexOf(id);
  const km = from >= 0 && to >= 0 ? table.km[from][to] : null;
  return Number.isFinite(km) && km > 0 ? km : null;
}

/** Bảng đường bộ từ OSRM; mất mạng hoặc máy chủ lỗi thì dùng bảng ước lượng. */
export async function fetchTravelTable(start, places) {
  const fallback = estimateTable(start, places);
  try {
    const json = await getJson(tableUrl([start, ...places]));
    return parseTable(json, fallback) || fallback;
  } catch {
    return fallback;
  }
}

export async function fetchPath(points) {
  try {
    return parsePath(await getJson(routeUrl(points)));
  } catch {
    return null;
  }
}
