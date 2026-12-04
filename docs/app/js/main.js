// TravelGo bản web cho iPhone (và mọi trình duyệt): cùng dữ liệu, cùng thuật toán, cùng Firebase với app Android.
import {
  distanceKm, formatKm, formatDuration, PROVINCES, isInVietnam, categoryLabel, CATEGORY_COLOR,
  mapsSearchUrl, mapsDirectionsUrl, mapsRouteUrl, plain, searchLocations,
} from "./geo.js";
import {
  FEATURED, ensureLoaded, nearbyPlaces, foodNear, searchPlaces, loadWiki, wikiOf, placeById, loadFoods, loadPlaces,
} from "./data.js";
import { MODES, MAX_PLACES, findBestRoute, evaluateRoute, fetchTravelTable, fetchPath, roadKmTo } from "./route.js";
import * as store from "./store.js";

const { state } = store;
const app = document.getElementById("app");
const tabs = document.getElementById("tabs");
const sheetRoot = document.getElementById("sheet-root");

// ---------------- Biểu tượng ----------------

const ICONS = {
  home: '<path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2h-4v-7H9v7H5a2 2 0 0 1-2-2z"/>',
  compass: '<circle cx="12" cy="12" r="10"/><polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>',
  user: '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
  search: '<circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>',
  back: '<polyline points="15 18 9 12 15 6"/>',
  right: '<polyline points="9 18 15 12 9 6"/>',
  down: '<polyline points="6 9 12 15 18 9"/>',
  up: '<polyline points="18 15 12 9 6 15"/>',
  heart: '<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>',
  pin: '<path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z"/><circle cx="12" cy="10" r="3"/>',
  clock: '<circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/>',
  tag: '<path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/>',
  map: '<polygon points="1 6 1 22 8 18 16 22 23 18 23 2 16 6 8 2 1 6"/><line x1="8" y1="2" x2="8" y2="18"/><line x1="16" y1="6" x2="16" y2="22"/>',
  list: '<line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/>',
  nav: '<polygon points="3 11 22 2 13 21 11 13 3 11"/>',
  directions: '<polyline points="15 14 20 9 15 4"/><path d="M4 20v-7a4 4 0 0 1 4-4h12"/>',
  check: '<polyline points="20 6 9 17 4 12"/>',
  x: '<line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/>',
  trash: '<polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/>',
  info: '<circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/>',
  wifiOff: '<line x1="1" y1="1" x2="23" y2="23"/><path d="M16.72 11.06A10.94 10.94 0 0 1 19 12.55"/><path d="M5 12.55a10.94 10.94 0 0 1 5.17-2.39"/><path d="M10.71 5.05A16 16 0 0 1 22.58 9"/><path d="M1.42 9a15.91 15.91 0 0 1 4.7-2.88"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><line x1="12" y1="20" x2="12.01" y2="20"/>',
  globe: '<circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/>',
  gps: '<circle cx="12" cy="12" r="10"/><line x1="22" y1="12" x2="18" y2="12"/><line x1="6" y1="12" x2="2" y2="12"/><line x1="12" y1="6" x2="12" y2="2"/><line x1="12" y1="22" x2="12" y2="18"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
  share: '<path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/>',
  plusSquare: '<rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/>',
  bell: '<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>',
  android: '<rect x="5" y="2" width="14" height="20" rx="2" ry="2"/><line x1="12" y1="18" x2="12.01" y2="18"/>',
};

function icon(name, fill = false) {
  const body = ICONS[name] || "";
  const attrs = fill
    ? 'fill="currentColor" stroke="currentColor" stroke-width="1.5"'
    : 'fill="none" stroke="currentColor" stroke-width="2"';
  return `<span class="ic"><svg viewBox="0 0 24 24" ${attrs} stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${body}</svg></span>`;
}

document.querySelectorAll("[data-icon]").forEach((el) => (el.outerHTML = icon(el.dataset.icon)));

// ---------------- Tiện ích ----------------

const esc = (s) =>
  String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);

const CATEGORY_EMOJI = { bien: "🏖️", nui: "⛰️", van_hoa: "🏛️", thanh_pho: "🏙️", thien_nhien: "🌳" };

function thumb(p, cls = "") {
  const color = CATEGORY_COLOR[p.category] || "#6B7A99";
  const ph = p.isFood ? p.dish : CATEGORY_EMOJI[p.category] || "📍";
  const img = p.imageUrl
    ? `<img src="${esc(p.imageUrl)}" alt="" loading="lazy" referrerpolicy="no-referrer" onerror="this.remove()">`
    : "";
  return `<div class="thumb ${cls}" style="background:linear-gradient(135deg, ${color}26, ${color}5c)"><span class="ph">${ph}</span>${img}</div>`;
}

function heartBtn(p) {
  const on = store.isFavorite(p.id);
  return `<button class="heart" data-fav="${esc(p.id)}" aria-label="${on ? "Bỏ yêu thích" : "Thêm vào yêu thích"} ${esc(p.name)}" aria-pressed="${on}">${icon("heart", on)}</button>`;
}

function me() {
  return state.location ? { lat: state.location.lat, lng: state.location.lng } : { lat: 16.0544, lng: 108.2022 };
}

/** Khoảng cách đường chim bay, ngắn hơn đường đi thật nên ghi "~" (Google Maps đo theo đường bộ). */
function distText(p) {
  const km = distanceKm(me(), p);
  return (km >= 0.1 ? "~" : "") + formatKm(km);
}

let toastTimer;
function toast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("show"), 2800);
}

function statusBox(kind, onRetry) {
  if (kind === "loading") return '<div class="status"><div class="spinner"></div></div>';
  if (kind === "empty") return `<div class="status">${icon("search")}<h3>Chưa có kết quả</h3><p>Thử đổi vị trí hoặc từ khoá khác.</p></div>`;
  const online = navigator.onLine;
  const html = `<div class="status">${icon(online ? "info" : "wifiOff")}<h3>${online ? "Máy chủ đang bận" : "Không có kết nối mạng"}</h3>
    <p>${online ? "Nguồn dữ liệu chưa trả lời. Đợi một chút rồi thử lại." : "Bật Wi-Fi hoặc dữ liệu di động. Có mạng lại, app sẽ tự tải lại."}</p>
    <button class="btn secondary" style="width:auto;margin:0 auto;height:42px" data-retry>Thử lại</button></div>`;
  if (onRetry) {
    setTimeout(() => app.querySelectorAll("[data-retry]").forEach((b) => (b.onclick = onRetry)));
    if (!online) window.addEventListener("online", onRetry, { once: true });
  }
  return html;
}

/** Mục Ăn uống trống: nói rõ là chỗ này chưa có quán trên bản đồ, không phải app lỗi. */
function noFoodBox(km) {
  return `<div class="status">${icon("search")}<h3>Chưa có quán quanh đây</h3><p>Trong ${km} km quanh vị trí này chưa có quán nào trên bản đồ OpenStreetMap. Thử chọn vị trí khác gần trung tâm hơn.</p></div>`;
}

function isStandalone() {
  return window.navigator.standalone === true || window.matchMedia("(display-mode: standalone)").matches;
}
const isIOS = /iP(hone|ad|od)/.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);

// ---------------- Bảng trượt và hộp thoại ----------------

function openSheet(html, onMount) {
  sheetRoot.innerHTML = `<div class="overlay"><div class="sheet" role="dialog" aria-modal="true"><div class="grab"></div>${html}</div></div>`;
  const overlay = sheetRoot.firstElementChild;
  overlay.addEventListener("click", (e) => {
    if (e.target === overlay || e.target.closest("[data-close]")) closeSheet();
  });
  onMount?.(overlay.querySelector(".sheet"));
}
function closeSheet() {
  sheetRoot.innerHTML = "";
}

function confirmDialog({ title, text, ok, danger = true }) {
  return new Promise((resolve) => {
    sheetRoot.innerHTML = `<div class="overlay center"><div class="dialog" role="alertdialog" aria-modal="true">
      <h2>${esc(title)}</h2><p>${esc(text)}</p>
      <div class="actions"><button class="btn white" data-no>Huỷ</button><button class="btn ${danger ? "danger" : "primary"}" data-yes>${esc(ok)}</button></div>
    </div></div>`;
    const done = (v) => {
      closeSheet();
      resolve(v);
    };
    sheetRoot.querySelector("[data-yes]").onclick = () => done(true);
    sheetRoot.querySelector("[data-no]").onclick = () => done(false);
  });
}

function infoDialog(title, html) {
  sheetRoot.innerHTML = `<div class="overlay center"><div class="dialog" role="dialog" aria-modal="true">
    <h2>${esc(title)}</h2><div class="muted" style="margin-bottom:18px">${html}</div>
    <button class="btn primary" data-ok>Đóng</button></div></div>`;
  sheetRoot.querySelector("[data-ok]").onclick = closeSheet;
}

function installHelp() {
  infoDialog(
    "Cài TravelGo lên iPhone",
    `<ol style="padding-left:20px;margin:0;line-height:1.7">
      <li>Mở trang này bằng <b>Safari</b>.</li>
      <li>Bấm nút <b>Chia sẻ</b> ${icon("share")} ở thanh dưới.</li>
      <li>Chọn <b>Thêm vào MH chính</b> ${icon("plusSquare")}, rồi bấm <b>Thêm</b>.</li>
    </ol><p style="margin:12px 0 0">Biểu tượng TravelGo hiện trên màn hình chính, mở ra toàn màn hình như app.</p>`,
  );
}

// ---------------- Yêu thích (nút tim dùng chung) ----------------

app.addEventListener("click", async (e) => {
  const btn = e.target.closest("[data-fav]");
  if (!btn) return;
  e.preventDefault();
  e.stopPropagation();
  const p = placeById(btn.dataset.fav);
  if (!p) return;
  const liked = !store.isFavorite(p.id);
  try {
    await store.setFavorite(p, liked);
    toast(liked ? "Đã lưu vào Địa điểm yêu thích" : "Đã bỏ khỏi yêu thích");
  } catch {
    toast("Chưa lưu được, thử lại sau");
  }
});

function refreshHearts() {
  document.querySelectorAll("[data-fav]").forEach((b) => {
    const on = store.isFavorite(b.dataset.fav);
    b.setAttribute("aria-pressed", on);
    b.innerHTML = icon("heart", on);
  });
  document.querySelectorAll("[data-fav-count]").forEach((el) => (el.textContent = state.favorites.size || ""));
}

// ---------------- Bảng quán ăn ----------------

function openFood(p) {
  const fav = store.isFavorite(p.id);
  openSheet(
    `<div class="row" style="align-items:flex-start">
       <div class="grow"><h2>${esc(p.name)}</h2><div class="muted">${esc(p.tagline)}</div></div>
       <button class="circle-btn" data-food-fav aria-label="Yêu thích">${icon("heart", fav)}</button>
     </div>
     <div class="row muted" style="margin:14px 0 4px">${icon("pin")}<span>${esc(p.address || "Chưa có địa chỉ")} · cách ${distText(p)}</span></div>
     <p class="muted small" style="margin:6px 0 16px">Ảnh, điểm đánh giá và giờ mở cửa xem trên Google Maps. Dữ liệu quán lấy từ OpenStreetMap.</p>
     <a class="btn primary" href="${mapsSearchUrl(p)}" target="_blank" rel="noopener">${icon("map")}Xem trên Google Maps</a>
     <a class="btn secondary" href="${mapsDirectionsUrl(p, me())}" target="_blank" rel="noopener">${icon("directions")}Chỉ đường</a>`,
    (sheet) => {
      sheet.querySelector("[data-food-fav]").onclick = async (ev) => {
        const liked = !store.isFavorite(p.id);
        try {
          await store.setFavorite(p, liked);
          ev.currentTarget.innerHTML = icon("heart", liked);
          toast(liked ? "Đã lưu vào Địa điểm yêu thích" : "Đã bỏ khỏi yêu thích");
        } catch {
          toast("Chưa lưu được, thử lại sau");
        }
      };
    },
  );
}

function openPlace(p) {
  if (p.isFood) openFood(p);
  else location.hash = `#/place/${encodeURIComponent(p.id)}`;
}

function bindOpen(root, list) {
  const map = new Map(list.map((p) => [p.id, p]));
  root.querySelectorAll("[data-open]").forEach((el) => {
    el.addEventListener("click", (e) => {
      if (e.target.closest("[data-fav]")) return;
      const p = map.get(el.dataset.open);
      if (p) openPlace(p);
    });
  });
}

function rowCard(p, extra = "") {
  return `<div class="card rowcard" data-open="${esc(p.id)}" role="button" tabindex="0">
    ${thumb(p)}
    <div class="grow">
      <div class="name ellipsis">${esc(p.name)}</div>
      <div class="sub ellipsis">${esc(p.tagline || categoryLabel(p.category))}</div>
      <div class="sub ellipsis">${esc(p.address || "")}</div>
      <div class="row" style="justify-content:space-between;margin-top:4px"><span class="dist">${distText(p)}</span>${extra}</div>
    </div>
    <div style="position:relative;width:34px;height:34px;align-self:flex-start">${heartBtn(p).replace('class="heart"', 'class="heart" style="top:0;right:0;background:var(--blue-light)"')}</div>
  </div>`;
}

function tile(p, badge = "") {
  return `<div class="card tile" data-open="${esc(p.id)}" role="button" tabindex="0">
    ${thumb(p).replace("</div>", `${badge ? `<span class="badge">${esc(badge)}</span>` : ""}${heartBtn(p)}</div>`)}
    <div class="body"><div class="name ellipsis">${esc(p.name)}</div>
    <div class="muted small ellipsis">${esc(p.address || p.tagline || "")}</div>
    <div class="link" style="font-size:13px;margin-top:4px">${distText(p)}</div></div>
  </div>`;
}

// ---------------- Bản đồ (Leaflet + OpenStreetMap) ----------------

let leafletReady = null;
function loadLeaflet() {
  leafletReady ||= new Promise((resolve, reject) => {
    const css = document.createElement("link");
    css.rel = "stylesheet";
    css.href = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.css";
    document.head.appendChild(css);
    const s = document.createElement("script");
    s.src = "https://unpkg.com/leaflet@1.9.4/dist/leaflet.js";
    s.onload = () => resolve(window.L);
    s.onerror = reject;
    document.head.appendChild(s);
  });
  return leafletReady;
}

async function makeMap(el, center) {
  const L = await loadLeaflet();
  const map = L.map(el, { zoomControl: false, attributionControl: true }).setView([center.lat, center.lng], 13);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: '© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a>',
  }).addTo(map);
  return { L, map };
}

const pinIcon = (L, text, cls = "") =>
  L.divIcon({ className: "", html: `<div class="pin ${cls}">${text}</div>`, iconSize: [30, 30], iconAnchor: [15, 15] });

// ---------------- Màn hình ----------------

const screens = {};

screens.login = async () => {
  tabs.hidden = true;
  app.innerHTML = `<section class="hero" style="background-image:url(img/banner.jpg)"><div>
    <div class="logo">${icon("nav", true)}</div>
    <h1>TravelGo</h1><p>Khám phá thế giới theo cách của bạn</p>
    ${state.firebase ? `<button class="btn white" data-google><img src="icons/google.svg" alt="" width="20" height="20">Tiếp tục với Google</button>` : ""}
    <button class="btn ${state.firebase ? "secondary" : "primary"}" data-guest>Dùng thử, không cần tài khoản</button>
    <div class="note">${
      state.firebase
        ? "Đăng nhập Google để giữ địa điểm yêu thích trên mọi máy, kể cả app Android."
        : "Bản web đang chạy chế độ trên máy: địa điểm yêu thích lưu trong trình duyệt này."
    }</div>
  </div></section>`;
  const go = () => (location.hash = state.location ? "#/home" : "#/location");
  app.querySelector("[data-google]")?.addEventListener("click", async (e) => {
    e.currentTarget.disabled = true;
    try {
      await store.signInGoogle();
      go();
    } catch (err) {
      e.currentTarget.disabled = false;
      const code = err?.code || "";
      if (code.includes("popup-closed") || code.includes("cancelled")) return;
      toast(
        code.includes("popup-blocked")
          ? "Trình duyệt chặn cửa sổ đăng nhập. Mở bằng Safari rồi thử lại, hoặc dùng thử không cần tài khoản."
          : "Không đăng nhập Google được. Thử lại, hoặc dùng thử không cần tài khoản.",
      );
    }
  });
  app.querySelector("[data-guest]").addEventListener("click", async (e) => {
    e.currentTarget.disabled = true;
    try {
      await store.signInGuest();
      go();
    } catch {
      e.currentTarget.disabled = false;
      toast("Chưa vào được chế độ Khách, kiểm tra mạng rồi thử lại.");
    }
  });
};

screens.location = async () => {
  tabs.hidden = true;
  app.innerHTML = `<section class="screen no-tabs pad">
    <div class="banner" style="margin:8px 0 0;background-image:url(img/banner.jpg)"><div><small>Khám phá quanh bạn</small><h3>Mỗi hành trình bắt đầu từ nơi bạn đứng</h3></div></div>
    <h1 class="title-xl" style="margin-top:22px">Cho phép truy cập vị trí</h1>
    <p class="muted">TravelGo dùng vị trí để gợi ý địa điểm và quán ăn gần bạn. Bạn có thể đổi tỉnh thành bất cứ lúc nào.</p>
    <div class="perm-list">
      <div class="card item">${icon("compass")}<div><b>Gợi ý gần bạn</b><div class="muted small">Điểm du lịch, quán ăn quanh vị trí hiện tại</div></div></div>
      <div class="card item">${icon("pin")}<div><b>Khoảng cách chính xác</b><div class="muted small">Biết nơi nào gần nhất để đi trước</div></div></div>
      <div class="card item">${icon("nav")}<div><b>Dẫn đường thuận tiện</b><div class="muted small">Tự xếp lộ trình ngắn nhất qua nhiều điểm</div></div></div>
    </div>
    <button class="btn primary" data-allow>${icon("gps")}Cho phép</button>
    <button class="btn white" style="margin-top:10px" data-later>Để sau, chọn tỉnh thành</button>
  </section>`;
  app.querySelector("[data-allow]").onclick = async (e) => {
    e.currentTarget.disabled = true;
    try {
      await store.useGps();
      location.hash = "#/home";
    } catch (err) {
      location.hash = `#/picker?why=${err.message}`;
    }
  };
  app.querySelector("[data-later]").onclick = () => (location.hash = "#/picker");
};

const WHY = {
  denied: "Bạn chưa cho phép vị trí. Trên iPhone vào Cài đặt → Quyền riêng tư → Dịch vụ định vị → Safari để bật lại, hoặc chọn tỉnh thành bên dưới.",
  unavailable: "Chưa lấy được vị trí từ GPS. Bật Dịch vụ định vị rồi thử lại, hoặc chọn tỉnh thành bên dưới.",
  timeout: "Lấy vị trí quá 15 giây. Thử lại ở nơi thoáng hơn, hoặc chọn tỉnh thành bên dưới.",
  unsupported: "Trình duyệt này không hỗ trợ định vị. Hãy chọn tỉnh thành bên dưới.",
};

screens.picker = async (params) => {
  tabs.hidden = true;
  const why = WHY[params.get("why")];
  app.innerHTML = `<section class="screen no-tabs">
    <div class="header">${state.location ? `<button class="circle-btn" data-back aria-label="Quay lại">${icon("back")}</button>` : '<span class="spacer"></span>'}<h1>Chọn vị trí</h1><span class="spacer"></span></div>
    ${why ? `<div class="notice" style="margin-top:0;background:var(--danger-light)"><p style="margin:0;color:var(--navy)">${esc(why)}</p></div>` : ""}
    <div class="pad" style="margin-top:12px"><button class="btn secondary" data-gps>${icon("gps")}Dùng vị trí hiện tại</button></div>
    <label class="searchbar">${icon("search")}<input type="search" placeholder="Tìm tỉnh thành, thành phố" aria-label="Tìm tỉnh thành, thành phố" data-q></label>
    <div class="card" style="margin:14px 20px 0" data-list></div>
  </section>`;
  const list = app.querySelector("[data-list]");
  // Thành phố, thị xã trong bộ dữ liệu (Phan Thiết, Đà Lạt, Sa Pa...): tải ở nền, có rồi thì tìm lại.
  let towns = [];
  let lastQuery = "";
  loadPlaces()
    .then((all) => {
      towns = all.filter((p) => p.isTown);
      if (lastQuery) render(lastQuery);
    })
    .catch(() => {});
  const row = (key, name, sub) =>
    `<button class="province" style="width:100%;text-align:left" data-k="${key}"><span><span style="display:block">${esc(name)}</span>${
      sub ? `<small style="color:var(--muted)">${esc(sub)}</small>` : ""
    }</span>${icon("right")}</button>`;
  const render = (q) => {
    lastQuery = q;
    const r = searchLocations(q, towns);
    const items = [
      ...r.provinces.map((p) => ({ ...p, sub: "" })),
      ...r.old.map((o) => ({ ...o, sub: `Tỉnh cũ, nay thuộc ${o.now}` })),
      ...r.towns.map((t) => ({ ...t, sub: t.tagline })),
    ];
    list.innerHTML = items.length
      ? items.map((it, i) => row(i, it.name, it.sub)).join("")
      : `<div class="status">Không tìm thấy “${esc(q)}”. Thử gõ tên tỉnh thành hoặc thành phố khác.</div>`;
    list.querySelectorAll("[data-k]").forEach((b) => {
      b.onclick = () => {
        const it = items[+b.dataset.k];
        store.setManualLocation(it.lat, it.lng, it.name);
        location.hash = "#/home";
      };
    });
  };
  render("");
  app.querySelector("[data-q]").oninput = (e) => render(e.target.value);
  app.querySelector("[data-back]")?.addEventListener("click", () => history.back());
  app.querySelector("[data-gps]").onclick = async (e) => {
    e.currentTarget.disabled = true;
    try {
      await store.useGps();
      location.hash = "#/home";
    } catch (err) {
      e.currentTarget.disabled = false;
      toast(WHY[err.message] || WHY.unavailable);
    }
  };
};

screens.home = async () => {
  tabs.hidden = false;
  const loc = state.location;
  const showInstall = isIOS && !isStandalone() && localStorage.getItem("tg.hideInstall") !== "1";
  app.innerHTML = `<section class="screen">
    <div class="loc">
      <button style="text-align:left" data-loc aria-label="Đổi vị trí">
        <div class="label">${loc?.manual ? "Đang xem" : "Vị trí hiện tại"}</div>
        <div class="place">${icon("pin")}<span class="ellipsis" data-loc-name>${esc(loc?.name || "Chọn vị trí")}</span>${icon("down")}</div>
      </button>
      <button class="circle-btn" data-bell aria-label="Thông báo">${icon("bell")}</button>
    </div>
    <a class="searchbar" href="#/search">${icon("search")}<span>Bạn muốn đi đâu?</span></a>
    ${
      loc && !isInVietnam(loc)
        ? `<div class="notice"><h3>${icon("globe")}Bạn đang ở ngoài Việt Nam</h3><p>TravelGo hiện chỉ có dữ liệu địa điểm và quán ăn ở Việt Nam. Chọn một tỉnh thành để xem gợi ý.</p><a class="btn primary" href="#/picker">Chọn tỉnh thành</a></div>`
        : ""
    }
    ${
      showInstall
        ? `<div class="notice"><h3>${icon("plusSquare")}Cài TravelGo lên iPhone</h3><p>Thêm vào Màn hình chính để mở toàn màn hình như app.</p><div class="row"><button class="btn primary" data-install>Xem cách cài</button><button class="link" data-hide-install>Để sau</button></div></div>`
        : ""
    }
    <a class="route-card" href="#/nearby">
      <span class="route-ic">${icon("nav", true)}</span>
      <span class="grow"><b>Lộ trình thông minh</b><span>Chọn 2 đến 5 điểm gần bạn, TravelGo tự xếp thứ tự đi ngắn nhất</span></span>
      ${icon("right")}
    </a>
    <a class="banner" href="#/explore" style="display:block;background-image:url(img/banner.jpg)"><div><small>Hành trình mùa hè</small><h3>Khám phá Việt Nam</h3><div>Vẻ đẹp bất tận, ngay trong tầm tay.</div><span class="cta">Khám phá ngay</span></div></a>
    <div class="section-head"><h2>Điểm đến nổi bật</h2><a class="link" href="#/explore">Xem tất cả</a></div>
    <div class="hscroll" data-featured>${FEATURED.map((p) => tile(p, "Nổi bật")).join("")}</div>
    <div class="section-head"><h2>Gần bạn</h2><a class="link" href="#/nearby">Xem tất cả</a></div>
    <div class="hscroll" data-near>${statusBox("loading")}</div>
    <div class="section-head"><h2>Ăn uống quanh bạn</h2><a class="link" href="#/explore?cat=food">Xem tất cả</a></div>
    <div class="list" data-food>${statusBox("loading")}</div>
  </section>`;
  app.querySelector("[data-loc]").onclick = () => (location.hash = "#/picker");
  app.querySelector("[data-bell]").onclick = () =>
    infoDialog("Thông báo", "Bạn chưa có thông báo nào.<br><br>Sắp ra mắt: báo cho bạn khi một quán trong danh sách yêu thích bị nhiều người báo đã đóng cửa.");
  app.querySelector("[data-install]")?.addEventListener("click", installHelp);
  app.querySelector("[data-hide-install]")?.addEventListener("click", (e) => {
    localStorage.setItem("tg.hideInstall", "1");
    e.currentTarget.closest(".notice").remove();
  });
  // Bấm thành phố nổi bật: đổi vị trí sang thành phố đó (giống HomeViewModel.goToCity bên Android).
  app.querySelectorAll("[data-featured] [data-open]").forEach((el) => {
    el.onclick = (e) => {
      if (e.target.closest("[data-fav]")) return;
      const c = FEATURED.find((f) => f.id === el.dataset.open);
      store.setManualLocation(c.lat, c.lng, c.name);
      toast(`Đã chuyển sang ${c.name}`);
      route();
    };
  });
  await ensureLoaded();
  const center = me();
  const near = app.querySelector("[data-near]");
  const food = app.querySelector("[data-food]");
  try {
    const list = (await nearbyPlaces(center)).slice(0, 10);
    near.innerHTML = list.length ? list.map((p) => tile(p)).join("") : statusBox("empty");
    bindOpen(near, list);
    loadWiki(list).then(() => {
      if (!near.isConnected) return;
      near.innerHTML = list.map((p) => tile(p)).join("");
      bindOpen(near, list);
    });
  } catch {
    near.innerHTML = statusBox("error", route);
  }
  try {
    const all = await foodNear(center);
    const list = all.slice(0, 5);
    food.innerHTML = list.length ? list.map((p) => rowCard(p)).join("") : noFoodBox(all.radiusKm);
    bindOpen(food, list);
  } catch {
    food.innerHTML = statusBox("error", route);
  }
};

const EXPLORE_CATS = [
  [null, "Tất cả"], ["bien", "Biển"], ["nui", "Núi"], ["thanh_pho", "Thành phố"],
  ["van_hoa", "Văn hóa"], ["thien_nhien", "Thiên nhiên"], ["food", "Ăn uống"],
];

/** Nhóm quán trong mục Ăn uống, giống bản Android: quán không có điểm đánh giá nên không xếp theo "Nổi bật". */
const FOOD_KINDS = [["all", "Tất cả"], ["quan_an", "Quán ăn"], ["quan_nuoc", "Cà phê, trà"]];
let foodQuery = ""; // chữ đang lọc quán, giữ lại khi đổi nhóm quán hoặc chuyển bản đồ

screens.explore = async (params) => {
  tabs.hidden = false;
  const cat = params.get("cat") || null;
  const isFood = cat === "food";
  const sort = params.get("sort") || "near";
  const kind = params.get("kind") || "all";
  const view = params.get("view") || "list";
  const link = (o) => {
    const q = new URLSearchParams({ ...(cat ? { cat } : {}), ...(isFood ? { kind } : { sort }), view, ...o });
    Object.keys(o).forEach((k) => o[k] == null && q.delete(k));
    if (o.cat !== undefined && o.cat !== "food") q.delete("kind");
    return `#/explore?${q}`;
  };
  const search = isFood
    ? `<label class="searchbar" style="margin-top:0">${icon("search")}<input type="search" enterkeyhint="search" placeholder="Tìm quán, món: phở, cà phê, ốc..." aria-label="Tìm quán ăn uống" data-fq value="${esc(foodQuery)}"></label>`
    : `<a class="searchbar" style="margin-top:0" href="#/search">${icon("search")}<span>Tìm địa điểm</span></a>`;
  const sortBar = isFood
    ? `<div class="chips" style="margin-top:8px">${FOOD_KINDS.map(([k, label]) => `<a class="chip ${k === kind ? "on" : ""}" href="${link({ kind: k })}">${label}</a>`).join("")}</div>`
    : `<div class="pad" style="margin-top:8px"><div class="segmented" role="tablist" aria-label="Sắp xếp">
      <a role="tab" aria-selected="${sort === "near"}" class="${sort === "near" ? "on" : ""}" href="${link({ sort: "near" })}">Gần nhất</a>
      <a role="tab" aria-selected="${sort === "top"}" class="${sort === "top" ? "on" : ""}" href="${link({ sort: "top" })}">Nổi bật</a>
    </div></div>`;
  app.innerHTML = `<section class="screen">
    <div class="header"><span class="spacer"></span><h1>Khám phá</h1><a class="circle-btn" href="${link({ view: view === "map" ? "list" : "map" })}" aria-label="${view === "map" ? "Xem danh sách" : "Xem bản đồ"}">${icon(view === "map" ? "list" : "map")}</a></div>
    ${search}
    <div class="chips">${EXPLORE_CATS.map(([k, label]) => `<a class="chip ${k === cat ? "on" : ""}" href="${link({ cat: k })}">${label}</a>`).join("")}</div>
    ${sortBar}
    <div data-content>${statusBox("loading")}</div>
  </section>`;
  const content = app.querySelector("[data-content]");
  const center = me();
  const where = state.location?.manual ? esc(state.location.name) : "bạn";

  const load = async () => {
    await ensureLoaded(isFood);
    if (isFood) return foodNear(center, { query: foodQuery, kind: kind === "all" ? null : kind });
    const list = (await nearbyPlaces(center)).filter((p) => !cat || p.category === cat);
    return [...list].sort((a, b) => (sort === "top" ? b.score - a.score : 0) || distanceKm(a, center) - distanceKm(b, center));
  };

  const showMap = async (list) => {
    content.innerHTML = '<div class="map" data-map></div><div data-pick style="margin-top:12px"></div>';
    try {
      const { L, map } = await makeMap(content.querySelector("[data-map]"), center);
      L.marker([center.lat, center.lng], { icon: pinIcon(L, "", "me dot") }).addTo(map);
      const pick = content.querySelector("[data-pick]");
      const bounds = [[center.lat, center.lng]];
      list.forEach((p) => {
        bounds.push([p.lat, p.lng]);
        L.marker([p.lat, p.lng], { icon: pinIcon(L, p.isFood ? p.dish : "", p.isFood ? "" : "dot") })
          .addTo(map)
          .on("click", () => {
            pick.innerHTML = `<div class="list">${rowCard(p)}</div>`;
            bindOpen(pick, [p]);
          });
      });
      map.fitBounds(bounds, { padding: [30, 30], maxZoom: 15 });
    } catch {
      content.innerHTML = statusBox("error", route);
    }
  };

  const showList = (list) => {
    const q = foodQuery.trim();
    const count = isFood
      ? `Có ${list.total} quán${q ? ` khớp “${esc(q)}”` : ""} trong ${list.radiusKm} km quanh ${where}${list.total > list.length ? `, hiện ${list.length} quán gần nhất` : ""}`
      : `${list.length} địa điểm trong 25 km quanh ${where}`;
    content.innerHTML = `${isFood ? "" : `<a class="route-card compact" href="#/nearby"><span class="route-ic">${icon("nav", true)}</span><span class="grow"><b>Tạo lộ trình từ các điểm này</b></span>${icon("right")}</a>`}
      <p class="pad muted small" style="margin:12px 0 8px">${count}</p><div class="list">${list.map((p) => rowCard(p)).join("")}</div>`;
    bindOpen(content, list);
  };

  let seq = 0;
  const show = async () => {
    const my = ++seq;
    let list;
    try {
      list = await load();
    } catch {
      content.innerHTML = statusBox("error", route);
      return;
    }
    if (my !== seq || !content.isConnected) return;
    if (!list.length) {
      content.innerHTML = isFood && foodQuery.trim()
        ? `<p class="pad muted" style="margin-top:16px">Không có quán nào khớp “${esc(foodQuery.trim())}” trong ${list.radiusKm} km quanh ${where}. Thử gõ tên món khác, ví dụ “cơm”, “bún”, “trà sữa”.</p>`
        : isFood
          ? noFoodBox(list.radiusKm)
          : statusBox("empty");
      return;
    }
    if (view === "map") {
      await showMap(list);
      return;
    }
    showList(list);
    if (!isFood) loadWiki(list.slice(0, 40)).then(() => my === seq && content.isConnected && showList(list));
  };

  const input = app.querySelector("[data-fq]");
  if (input) {
    let timer;
    input.oninput = () => {
      foodQuery = input.value;
      clearTimeout(timer);
      timer = setTimeout(show, 250);
    };
    input.onkeydown = (e) => {
      if (e.key === "Enter") input.blur(); // đóng bàn phím; không trả về false vì sẽ chặn mọi phím khác
    };
  }
  await show();
};

screens.search = async (params) => {
  tabs.hidden = true;
  app.innerHTML = `<section class="screen no-tabs">
    <div class="header" style="padding-bottom:0"><button class="circle-btn" data-back aria-label="Quay lại">${icon("back")}</button>
      <label class="searchbar grow" style="margin:0">${icon("search")}<input type="search" enterkeyhint="search" placeholder="Bạn muốn đi đâu?" aria-label="Tìm địa điểm" data-q value="${esc(params.get("q") || "")}"></label></div>
    <div data-res style="margin-top:16px"><p class="pad muted">Gõ tên địa điểm hoặc thành phố, có dấu hay không dấu đều được.</p></div>
  </section>`;
  const input = app.querySelector("[data-q]");
  const res = app.querySelector("[data-res]");
  app.querySelector("[data-back]").onclick = () => history.back();
  let timer;
  let seq = 0;
  const run = async () => {
    const q = input.value.trim();
    history.replaceState(null, "", `#/search?q=${encodeURIComponent(q)}`);
    if (q.length < 2) {
      res.innerHTML = '<p class="pad muted">Gõ ít nhất 2 chữ.</p>';
      return;
    }
    const my = ++seq;
    res.innerHTML = statusBox("loading");
    try {
      const list = await searchPlaces(q, me());
      if (my !== seq) return;
      res.innerHTML = list.length ? `<div class="list">${list.map((p) => rowCard(p)).join("")}</div>` : statusBox("empty");
      bindOpen(res, list);
      loadWiki(list).then(() => {
        if (my !== seq || !res.isConnected) return;
        res.innerHTML = `<div class="list">${list.map((p) => rowCard(p)).join("")}</div>`;
        bindOpen(res, list);
      });
    } catch {
      if (my === seq) res.innerHTML = statusBox("error", run);
    }
  };
  input.oninput = () => {
    clearTimeout(timer);
    timer = setTimeout(run, 300);
  };
  if (input.value) run();
  else setTimeout(() => input.focus(), 50);
};

screens.place = async (params, id) => {
  tabs.hidden = true;
  await ensureLoaded(true);
  const p = placeById(id);
  if (!p) {
    app.innerHTML = `<section class="screen no-tabs"><div class="header"><button class="circle-btn" data-back>${icon("back")}</button><h1>Chi tiết</h1><span class="spacer"></span></div>${statusBox("empty")}</section>`;
    app.querySelector("[data-back]").onclick = () => history.back();
    return;
  }
  // Quãng đường đi thật từ OSRM; chưa có (đang hỏi / mất mạng) thì dùng số đường chim bay.
  // Luôn ghi "~": số OSRM vẫn có thể lệch Google Maps 1-4 km (khác bản đồ, khác cách chọn đường).
  let roadKm = null;
  const render = () => {
    const w = wikiOf(p.id);
    const desc = w?.description || p.tagline || "";
    app.innerHTML = `<section class="no-tabs" style="padding-bottom:calc(var(--safe-bottom) + 96px)">
      <div class="detail-hero">${thumb(p)}
        <div class="top"><button class="circle-btn glass" data-back aria-label="Quay lại">${icon("back")}</button>
        <button class="circle-btn glass" data-fav="${esc(p.id)}" aria-label="Yêu thích" style="color:var(--blue)">${icon("heart", store.isFavorite(p.id))}</button></div></div>
      <div class="detail-body">
        <h1>${esc(p.name)}</h1>
        ${p.tagline ? `<span class="tag">${esc(p.tagline)}</span>` : ""}
        ${p.address ? `<div class="row muted" style="margin-top:10px">${icon("pin")}<span>${esc(p.address)}</span></div>` : ""}
        <div class="info3">
          <div class="card">${icon("nav")}<div class="k">Cách bạn</div><div class="v">${roadKm != null ? "~" + formatKm(roadKm) : distText(p)}</div></div>
          <div class="card">${icon("clock")}<div class="k">Tham quan</div><div class="v">~${formatDuration(p.stayMinutes || 60)}</div></div>
          <div class="card">${icon("tag")}<div class="k">Loại</div><div class="v">${categoryLabel(p.category)}</div></div>
        </div>
        <h2 style="font-size:18px;margin:0 0 6px">Giới thiệu</h2>
        <p class="prose">${esc(w?.description ? desc : "Chưa có phần giới thiệu cho địa điểm này. Bạn có thể xem thêm ảnh và đánh giá trên Google Maps.")}</p>
        <p class="muted small">Dữ liệu: OpenStreetMap${w?.description ? ", Wikipedia" : ""}. Thời gian tham quan là ước lượng.</p>
      </div>
    </section>
    <div class="actionbar">
      <a class="btn secondary" href="${mapsSearchUrl(p)}" target="_blank" rel="noopener">Google Maps</a>
      <a class="btn primary" href="${mapsDirectionsUrl(p, me())}" target="_blank" rel="noopener">${icon("directions")}Chỉ đường</a>
    </div>`;
    app.querySelector("[data-back]").onclick = () => (history.length > 1 ? history.back() : (location.hash = "#/home"));
  };
  render();
  const here = location.hash;
  fetchTravelTable(me(), [p]).then((table) => {
    const km = roadKmTo(table, p.id);
    if (km != null && location.hash === here) {
      roadKm = km;
      render();
    }
  });
  if (!wikiOf(p.id) && p.wikipedia) {
    await loadWiki([p]);
    if (location.hash.startsWith("#/place/")) render();
  }
};

screens.nearby = async () => {
  tabs.hidden = true;
  app.innerHTML = `<section class="screen no-tabs" style="padding-bottom:calc(var(--safe-bottom) + 96px)">
    <div class="header"><button class="circle-btn" data-back aria-label="Quay lại">${icon("back")}</button><h1>Chọn điểm cho lộ trình</h1><span class="spacer"></span></div>
    <p class="pad muted" style="margin-top:0">Đã chọn sẵn ${MAX_PLACES} điểm gần nhất. Bấm để bỏ hoặc thêm (2 đến ${MAX_PLACES} điểm), rồi bấm Tạo lộ trình.</p>
    <div data-list>${statusBox("loading")}</div>
  </section>
  <div class="actionbar"><button class="btn primary" data-go disabled>${icon("nav")}Tạo lộ trình</button></div>`;
  app.querySelector("[data-back]").onclick = () => history.back();
  await ensureLoaded();
  const center = me();
  const listEl = app.querySelector("[data-list]");
  const go = app.querySelector("[data-go]");
  let list = (await nearbyPlaces(center)).sort((a, b) => distanceKm(a, center) - distanceKm(b, center)).slice(0, 20);
  if (!list.length) {
    listEl.innerHTML = statusBox("empty");
    return;
  }
  const chosen = new Set(list.slice(0, MAX_PLACES).map((p) => p.id)); // chọn sẵn 5 điểm gần nhất
  const update = () => {
    go.disabled = chosen.size < 2;
    go.innerHTML = `${icon("nav")}Tạo lộ trình (${chosen.size} điểm)`;
  };
  const render = () => {
    listEl.innerHTML = `<div class="list">${list
      .map((p) => {
        const on = chosen.has(p.id);
        return `<div class="card rowcard ${on ? "selected" : ""}" data-toggle="${esc(p.id)}" role="checkbox" aria-checked="${on}" tabindex="0" aria-label="${esc(p.name)}, ${on ? "đã chọn cho lộ trình" : "chưa chọn"}">
          ${thumb(p)}<div class="grow"><div class="name ellipsis">${esc(p.name)}</div><div class="sub ellipsis">${esc(p.tagline || categoryLabel(p.category))}</div><span class="dist">${distText(p)}</span></div>
          <div class="check">${on ? icon("check") : ""}</div></div>`;
      })
      .join("")}</div>`;
    listEl.querySelectorAll("[data-toggle]").forEach((el) => {
      el.onclick = () => {
        const id = el.dataset.toggle;
        if (chosen.has(id)) chosen.delete(id);
        else if (chosen.size >= MAX_PLACES) return toast(`Chỉ chọn tối đa ${MAX_PLACES} điểm`);
        else chosen.add(id);
        render();
        update();
      };
    });
  };
  render();
  update();
  loadWiki(list).then(() => listEl.isConnected && render());
  go.onclick = () => {
    const ids = list.filter((p) => chosen.has(p.id)).map((p) => p.id);
    location.hash = `#/route?ids=${encodeURIComponent(ids.join(","))}`;
  };
};

screens.route = async (params) => {
  tabs.hidden = true;
  await ensureLoaded(true);
  const places = (params.get("ids") || "").split(",").map(placeById).filter(Boolean).slice(0, MAX_PLACES);
  const start = me();
  app.innerHTML = `<section class="screen no-tabs" style="padding-bottom:calc(var(--safe-bottom) + 96px)">
    <div class="header"><button class="circle-btn" data-back aria-label="Quay lại">${icon("back")}</button><h1>Lộ trình thông minh</h1><span class="spacer"></span></div>
    <div class="pad"><div class="segmented" role="tablist">${Object.entries(MODES).map(([k, v]) => `<button role="tab" data-mode="${k}">${v}</button>`).join("")}</div></div>
    <div class="map small" data-map></div>
    <div data-body>${statusBox("loading")}</div>
  </section>
  <div class="actionbar"><a class="btn primary" data-start target="_blank" rel="noopener">${icon("nav")}Bắt đầu dẫn đường</a></div>`;
  app.querySelector("[data-back]").onclick = () => history.back();
  if (places.length < 2) {
    app.querySelector("[data-body]").innerHTML = statusBox("empty");
    return;
  }
  const table = await fetchTravelTable(start, places);
  let mode = "SHORTEST";
  let result = findBestRoute(start, places, mode, table);
  let custom = false;
  let mapObj = null;
  let layers = [];

  const body = app.querySelector("[data-body]");
  const startBtn = app.querySelector("[data-start]");

  const drawMap = async () => {
    try {
      if (!mapObj) mapObj = await makeMap(app.querySelector("[data-map]"), start);
      const { L, map } = mapObj;
      layers.forEach((l) => l.remove());
      layers = [];
      const pts = [start, ...result.order];
      const roundTrip = mode === "ROUND_TRIP";
      layers.push(L.marker([start.lat, start.lng], { icon: pinIcon(L, "", "me") }).addTo(map));
      result.order.forEach((p, i) => layers.push(L.marker([p.lat, p.lng], { icon: pinIcon(L, i + 1) }).addTo(map)));
      const straight = [...pts, ...(roundTrip ? [start] : [])].map((p) => [p.lat, p.lng]);
      const line = L.polyline(straight, { color: "#1A73F0", weight: 4, opacity: 0.5, dashArray: "6 8" }).addTo(map);
      layers.push(line);
      map.fitBounds(straight, { padding: [30, 30] });
      const path = await fetchPath([...pts, ...(roundTrip ? [start] : [])]);
      if (path && line._map) {
        line.setLatLngs(path);
        line.setStyle({ dashArray: null, opacity: 0.9 });
      }
    } catch {
      /* không tải được bản đồ: vẫn còn danh sách điểm và số liệu */
    }
  };

  const render = () => {
    app.querySelectorAll("[data-mode]").forEach((b) => b.classList.toggle("on", !custom && b.dataset.mode === mode));
    const stay = result.order.reduce((s, p) => s + (p.stayMinutes || 60), 0);
    body.innerHTML = `
      <div class="stats">
        <div class="card"><div class="v">${formatKm(result.totalKm)}</div><div class="k">Quãng đường</div></div>
        <div class="card"><div class="v">${formatDuration(result.totalMinutes)}</div><div class="k">Di chuyển</div></div>
        <div class="card"><div class="v">${formatDuration(result.totalMinutes + stay)}</div><div class="k">Cả chuyến</div></div>
      </div>
      <p class="pad muted small" style="margin:10px 0">${custom ? "Thứ tự bạn tự xếp. " : ""}${
        result.byRoad ? "Quãng đường đo theo đường bộ (OSRM), thời gian tính cho ô tô, chưa tính kẹt xe." : "Chưa tải được đường bộ, đang ước lượng bằng 1,3 lần đường chim bay."
      }</p>
      <div class="list">${result.order
        .map(
          (p, i) => `<div class="card stop"><div class="num">${i + 1}</div>
            <div class="grow" data-open="${esc(p.id)}" role="button"><div class="name ellipsis" style="font-weight:700">${esc(p.name)}</div>
            <div class="muted small">${formatKm(result.legKm[i])} · ${formatDuration(result.legMinutes[i])} đi · ~${formatDuration(p.stayMinutes || 60)} tham quan</div></div>
            <div class="arrows"><button data-move="${i},-1" aria-label="Đưa ${esc(p.name)} lên" ${i === 0 ? "disabled" : ""}>${icon("up")}</button>
            <button data-move="${i},1" aria-label="Đưa ${esc(p.name)} xuống" ${i === result.order.length - 1 ? "disabled" : ""}>${icon("down")}</button></div></div>`,
        )
        .join("")}
      ${mode === "ROUND_TRIP" ? `<div class="card stop"><div class="num" style="background:var(--navy)">${icon("home")}</div><div class="grow"><b>Quay về điểm xuất phát</b><div class="muted small">${formatKm(result.returnKm)} · ${formatDuration(result.returnMinutes)}</div></div></div>` : ""}
      </div>`;
    bindOpen(body, result.order);
    body.querySelectorAll("[data-move]").forEach((b) => {
      b.onclick = () => {
        const [i, d] = b.dataset.move.split(",").map(Number);
        const order = [...result.order];
        [order[i], order[i + d]] = [order[i + d], order[i]];
        custom = true;
        result = evaluateRoute(start, order, mode, table);
        render();
        drawMap();
      };
    });
    startBtn.href = mapsRouteUrl(start, result.order, mode === "ROUND_TRIP");
  };
  app.querySelectorAll("[data-mode]").forEach((b) => {
    b.onclick = () => {
      mode = b.dataset.mode;
      custom = false;
      result = findBestRoute(start, places, mode, table);
      render();
      drawMap();
    };
  });
  render();
  drawMap();
};

screens.profile = async () => {
  tabs.hidden = false;
  const u = state.user;
  const initial = (u?.name || "K").trim()[0].toUpperCase();
  app.innerHTML = `<section class="screen">
    <div class="header"><span class="spacer"></span><h1>Cá nhân</h1><span class="spacer"></span></div>
    <div class="card profile-card">
      <div class="avatar">${u?.photo ? `<img src="${esc(u.photo)}" alt="" referrerpolicy="no-referrer">` : esc(initial)}</div>
      <div style="font-weight:800;font-size:20px">${esc(u?.name || "")}</div>
      ${u?.email ? `<div class="muted">${esc(u.email)}</div>` : ""}
      <span class="tag" style="margin-top:8px">${u?.isGuest ? "Đăng nhập bằng Khách" : `Đăng nhập bằng ${esc(u?.provider || "")}`}</span>
    </div>
    <div class="group-title">Tài khoản và tuỳ chọn</div>
    <div class="card group">
      <a class="setting" href="#/favorites"><span class="icbox">${icon("heart")}</span><span class="grow">Địa điểm yêu thích</span><span class="trail"><span data-fav-count>${state.favorites.size || ""}</span>${icon("right")}</span></a>
      <button class="setting" data-loc><span class="icbox">${icon("pin")}</span><span class="grow">Vị trí</span><span class="trail"><span class="ellipsis" style="max-width:160px" data-loc-name>${esc(state.location?.name || "")}</span>${icon("right")}</span></button>
      ${isStandalone() ? "" : `<button class="setting" data-install><span class="icbox">${icon("plusSquare")}</span><span class="grow">Cài lên màn hình chính</span><span class="trail">${icon("right")}</span></button>`}
      <a class="setting" href="../privacy.html" target="_blank" rel="noopener"><span class="icbox">${icon("shield")}</span><span class="grow">Chính sách quyền riêng tư</span><span class="trail">${icon("right")}</span></a>
      <a class="setting" href="https://github.com/NTBinh1206/TravelGo-/releases" target="_blank" rel="noopener"><span class="icbox">${icon("android")}</span><span class="grow">Tải app Android (APK)</span><span class="trail">${icon("right")}</span></a>
    </div>
    <div class="card group" style="margin-top:14px">
      <button class="setting danger" data-logout><span class="icbox">${icon("logout")}</span><span class="grow">Đăng xuất</span></button>
      <button class="setting danger" data-delete><span class="icbox">${icon("trash")}</span><span class="grow">Xoá tài khoản</span></button>
    </div>
    <p class="pad muted small" style="text-align:center;margin-top:18px">TravelGo bản web · Dữ liệu © OpenStreetMap, Wikipedia</p>
  </section>`;
  app.querySelector("[data-loc]").onclick = () => (location.hash = "#/picker");
  app.querySelector("[data-install]")?.addEventListener("click", installHelp);
  app.querySelector("[data-logout]").onclick = async () => {
    if (u?.isGuest) {
      const n = state.favorites.size;
      const ok = await confirmDialog({
        title: "Đăng xuất khỏi chế độ Khách?",
        text: `Tài khoản Khách không đăng nhập lại được. Đăng xuất sẽ xoá tài khoản này${n ? ` và ${n} địa điểm yêu thích` : ""}.${state.firebase ? " Muốn giữ lại, hãy đăng nhập bằng Google." : ""}`,
        ok: "Đăng xuất",
      });
      if (!ok) return;
    }
    await store.signOut();
    location.hash = "#/login";
  };
  app.querySelector("[data-delete]").onclick = async () => {
    const ok = await confirmDialog({
      title: "Xoá tài khoản?",
      text: "Tài khoản và danh sách địa điểm yêu thích sẽ bị xoá vĩnh viễn, không khôi phục được.",
      ok: "Xoá vĩnh viễn",
    });
    if (!ok) return;
    try {
      await store.deleteAccount();
      location.hash = "#/login";
    } catch (e) {
      toast(e.message?.startsWith("Vì bảo mật") ? e.message : "Chưa xoá được tài khoản, thử lại sau.");
    }
  };
};

screens.favorites = async () => {
  tabs.hidden = true;
  app.innerHTML = `<section class="screen no-tabs">
    <div class="header"><button class="circle-btn" data-back aria-label="Quay lại">${icon("back")}</button><h1>Địa điểm yêu thích</h1><span class="spacer"></span></div>
    <div data-list>${statusBox("loading")}</div></section>`;
  app.querySelector("[data-back]").onclick = () => history.back();
  await ensureLoaded(true);
  const el = app.querySelector("[data-list]");
  const ids = [...state.favorites.keys()];
  const list = ids.map(placeById).filter(Boolean);
  if (!ids.length) {
    el.innerHTML = `<div class="status">${icon("heart")}<h3>Chưa có địa điểm yêu thích</h3>
      <p>Bấm biểu tượng trái tim ở Trang chủ, Khám phá hoặc màn Chi tiết để lưu lại nơi bạn muốn đến.</p>
      <a class="btn primary" style="width:auto;display:inline-flex" href="#/explore">Khám phá địa điểm</a></div>`;
    return;
  }
  const missing = ids.length - list.length;
  const sights = list.filter((p) => !p.isFood).sort((a, b) => distanceKm(a, me()) - distanceKm(b, me())).slice(0, MAX_PLACES);
  el.innerHTML = `${sights.length >= 2 ? `<a class="route-card compact" style="margin-top:0" href="#/route?ids=${encodeURIComponent(sights.map((p) => p.id).join(","))}"><span class="route-ic">${icon("nav", true)}</span><span class="grow"><b>Tạo lộ trình từ ${sights.length} điểm đã lưu</b><span>${list.length > sights.length ? `Lấy ${sights.length} điểm gần bạn nhất` : "Tự xếp thứ tự đi ngắn nhất"}</span></span>${icon("right")}</a>` : ""}
    <p class="pad muted small" style="margin:12px 0 10px">${list.length} địa điểm đã lưu</p><div class="list">${list.map((p) => rowCard(p)).join("")}</div>
    ${missing ? `<p class="pad muted small">Còn ${missing} địa điểm lưu từ app Android chưa có trong bộ dữ liệu web.</p>` : ""}`;
  bindOpen(el, list);
  loadWiki(list).then(() => {
    if (!el.isConnected) return;
    el.querySelector(".list").innerHTML = list.map((p) => rowCard(p)).join("");
    bindOpen(el, list);
  });
};

// ---------------- Điều hướng ----------------

const NEEDS_LOCATION = ["home", "explore", "search", "place", "nearby", "route", "favorites", "profile"];

async function route() {
  closeSheet();
  const [path, query = ""] = location.hash.replace(/^#\/?/, "").split("?");
  const [name, arg] = path.split("/");
  const params = new URLSearchParams(query);
  let target = screens[name] ? name : "home";
  if (!state.user && target !== "login") target = "login";
  else if (state.user && target === "login") target = "home";
  if (state.user && !state.location && NEEDS_LOCATION.includes(target)) target = "location";
  if (`#/${target}` !== `#/${name}` && target !== name) {
    history.replaceState(null, "", `#/${target}`);
  }
  tabs.querySelectorAll("a").forEach((a) => a.classList.toggle("active", a.dataset.tab === target));
  window.scrollTo(0, 0);
  try {
    await screens[target](params, arg ? decodeURIComponent(arg) : undefined);
  } catch (e) {
    console.error(e);
    app.innerHTML = `<section class="screen">${statusBox("error", route)}</section>`;
  }
}

window.addEventListener("hashchange", route);
window.addEventListener("online", () => toast("Đã có mạng trở lại"));
store.subscribe(() => {
  refreshHearts();
  // Tên xã, phường tra xong sau khi màn hình đã vẽ: cập nhật chữ tại chỗ.
  if (state.location) document.querySelectorAll("[data-loc-name]").forEach((el) => (el.textContent = state.location.name));
  // Đang ở màn Yêu thích mà danh sách đổi (bỏ tim, máy khác thêm): vẽ lại danh sách.
  if (location.hash.startsWith("#/favorites") && state.ready) screens.favorites();
});

(async function start() {
  await store.initStore();
  store.refreshGpsOnStart();
  // Tải sẵn bộ dữ liệu ăn uống trong lúc người dùng xem Trang chủ.
  ensureLoaded().then(() => setTimeout(() => loadFoods(), 1500));
  route();
  if ("serviceWorker" in navigator) {
    // Có bản mới (service worker mới nhận quyền) thì tải lại trang một lần để dùng ngay.
    let reloaded = false;
    navigator.serviceWorker.addEventListener("controllerchange", () => {
      if (!reloaded && navigator.serviceWorker.controller) {
        reloaded = true;
        location.reload();
      }
    });
    navigator.serviceWorker.register("sw.js", { updateViaCache: "none" }).then((r) => r.update()).catch(() => {});
  }
})();
