// Service worker: lưu sẵn giao diện và bộ dữ liệu để mở nhanh, mất mạng vẫn xem được danh sách đã tải.
// Đổi VERSION mỗi lần cập nhật bản web để iPhone tải bản mới.
const VERSION = "travelgo-web-11";
const SHELL = [
  "./", "index.html", "app.css", "app.css?v=4", "js/main.js?v=6", "manifest.webmanifest",
  "js/main.js", "js/data.js", "js/geo.js", "js/route.js", "js/store.js", "js/config.js",
  "data/places_vn.tsv", "data/food_vn.tsv",
  "img/banner.jpg", "img/da_nang.jpg", "img/nha_trang.jpg", "img/hoi_an.jpg",
  "icons/icon-192.png", "icons/apple-touch-icon.png", "icons/google.svg",
];

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(VERSION).then((c) => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (e) => {
  e.waitUntil(
    caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== VERSION).map((k) => caches.delete(k)))).then(() => self.clients.claim()),
  );
});

self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== "GET") return;
  if (url.origin === location.origin) {
    // Tệp của app: luôn hỏi máy chủ có bản mới không (no-cache, bỏ qua bộ nhớ đệm 10 phút của GitHub Pages),
    // mất mạng thì dùng bản đã lưu.
    e.respondWith(
      fetch(new Request(e.request.url, { cache: "no-cache", credentials: "same-origin" }))
        .then((res) => {
          const copy = res.clone();
          caches.open(VERSION).then((c) => c.put(e.request, copy));
          return res;
        })
        .catch(() => caches.match(e.request).then((r) => r || caches.match("index.html"))),
    );
  } else if (url.hostname === "tile.openstreetmap.org" || url.hostname.endsWith("wikimedia.org")) {
    // Ô bản đồ và ảnh Wikipedia: dùng bản đã lưu nếu có, để xem lại khi mất mạng.
    e.respondWith(
      caches.open(`${VERSION}-media`).then((c) =>
        c.match(e.request).then(
          (hit) =>
            hit ||
            fetch(e.request).then((res) => {
              if (res.ok || res.type === "opaque") c.put(e.request, res.clone());
              return res;
            }),
        ),
      ),
    );
  }
});
