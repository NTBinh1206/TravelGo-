// Tài khoản, vị trí, yêu thích.
// Có FIREBASE_CONFIG: đăng nhập Google / Khách bằng Firebase, yêu thích lưu ở users/{uid}/favorites giống app Android
// (cùng luật Firestore, đăng nhập cùng tài khoản Google thì thấy cùng danh sách).
// Chưa có: chạy ở chế độ trên máy, yêu thích lưu trong trình duyệt.
import { FIREBASE_CONFIG } from "./config.js";
import { nearestProvince, distanceKm, plain } from "./geo.js";

const FB = "https://www.gstatic.com/firebasejs/10.14.1";
const LS = {
  location: "tg.location",
  localUser: "tg.localUser",
  localFav: "tg.favorites",
};

const listeners = new Set();
export const state = {
  ready: false,
  firebase: !!FIREBASE_CONFIG,
  user: null, // {uid, name, email, photo, provider, isGuest}
  favorites: new Map(), // id -> {name, addedAt}
  location: readJson(LS.location), // {lat, lng, name, manual}
};

export function subscribe(fn) {
  listeners.add(fn);
  return () => listeners.delete(fn);
}
function emit() {
  listeners.forEach((fn) => fn(state));
}

function readJson(key) {
  try {
    return JSON.parse(localStorage.getItem(key) || "null");
  } catch {
    return null;
  }
}
function writeJson(key, value) {
  try {
    if (value == null) localStorage.removeItem(key);
    else localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* Safari chế độ riêng tư có thể chặn bộ nhớ: bỏ qua, chỉ mất phần ghi nhớ */
  }
}

// ---------------- Vị trí ----------------

/** Người dùng tự chọn tỉnh / thành phố: giữ lại, lần mở sau GPS không ghi đè (giống isManual bên Android). */
export function setManualLocation(lat, lng, name) {
  state.location = { lat, lng, name, manual: true };
  writeJson(LS.location, state.location);
  emit();
}

/** Lấy GPS của máy (Safari sẽ hỏi quyền vị trí). Lỗi thì ném ra mã lỗi để màn hình báo đúng. */
export function useGps() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject(new Error("unsupported"));
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const p = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        const old = state.location;
        // Vẫn ở gần chỗ cũ (dưới 300 m) thì giữ tên xã, phường đã tra, khỏi nháy về "Gần ..." mỗi lần mở app.
        const keep = old && !old.manual && old.detailed && distanceKm(old, p) < 0.3;
        const near = nearestProvince(p);
        const name = keep ? old.name : near ? `Gần ${near.name}` : "Vị trí của bạn";
        state.location = { ...p, name, manual: false, detailed: !!keep };
        writeJson(LS.location, state.location);
        emit();
        resolve(state.location);
        if (!keep) nameFromGps(p);
      },
      (err) => reject(new Error(err.code === 1 ? "denied" : err.code === 3 ? "timeout" : "unavailable")),
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 120000 },
    );
  });
}

/**
 * Tên chi tiết cho vị trí GPS, ví dụ "Xã Đông Thạnh, TP.HCM" hay "Phường Xuân Hương - Đà Lạt, Lâm Đồng".
 * address là phần address của Nominatim reverse: xã, phường nằm ở suburb hoặc city_district, tỉnh ở state hoặc city.
 */
export function wardName(address) {
  const a = address || {};
  const ward = a.suburb || a.city_district || a.quarter || a.village || a.town || "";
  const rawProvince = a.state || a.city || "";
  const province = /Hồ Chí Minh/.test(rawProvince)
    ? "TP.HCM" // ngắn để vừa một dòng ở Trang chủ
    : rawProvince.replace(/^(Thành phố|Thành Phố|Tỉnh)\s+/, "").trim();
  if (!ward) return province;
  if (!province || plain(ward) === plain(province)) return ward;
  return `${ward}, ${province}`;
}

/** Hỏi Nominatim tên xã, phường của toạ độ GPS. Lỗi hoặc mất mạng thì giữ tên "Gần ...". */
async function nameFromGps(p) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=16&accept-language=vi&addressdetails=1&lat=${p.lat}&lon=${p.lng}`,
    );
    if (!res.ok) return;
    const name = wardName((await res.json()).address);
    const now = state.location;
    // Trong lúc chờ, người dùng đã tự chọn tỉnh khác hoặc GPS đã đổi: không ghi đè.
    if (!name || !now || now.manual || now.lat !== p.lat || now.lng !== p.lng) return;
    state.location = { ...now, name, detailed: true };
    writeJson(LS.location, state.location);
    emit();
  } catch {
    /* giữ tên cũ */
  }
}

/** Mở app: đã có quyền vị trí và người dùng không tự chọn tỉnh thì cập nhật GPS ngầm. */
export async function refreshGpsOnStart() {
  if (!state.location || state.location.manual) return;
  try {
    const perm = await navigator.permissions?.query({ name: "geolocation" });
    if (perm && perm.state !== "granted") return;
    await useGps();
  } catch {
    /* giữ vị trí cũ */
  }
}

// ---------------- Firebase ----------------

let fb = null; // các hàm Firebase đã tải
let unsubFav = null;

async function loadFirebase() {
  const [app, auth, fs] = await Promise.all([
    import(`${FB}/firebase-app.js`),
    import(`${FB}/firebase-auth.js`),
    import(`${FB}/firebase-firestore.js`),
  ]);
  const a = app.initializeApp(FIREBASE_CONFIG);
  fb = { ...auth, ...fs, auth: auth.getAuth(a), db: fs.getFirestore(a) };
  await auth.setPersistence(fb.auth, auth.browserLocalPersistence).catch(() => {});
  return fb;
}

function toUser(u) {
  if (!u) return null;
  return {
    uid: u.uid,
    name: u.isAnonymous ? "Khách" : u.displayName || "Người dùng",
    email: u.isAnonymous ? "" : u.email || "",
    photo: u.isAnonymous ? "" : u.photoURL || "",
    provider: u.isAnonymous ? "Khách" : "Google",
    isGuest: u.isAnonymous,
  };
}

export async function initStore() {
  if (!state.firebase) {
    state.user = readJson(LS.localUser);
    const fav = readJson(LS.localFav) || [];
    state.favorites = new Map(fav.map((f) => [f.id, f]));
    state.ready = true;
    emit();
    return;
  }
  try {
    await loadFirebase();
  } catch {
    // Không tải được Firebase (mất mạng): vẫn cho dùng ở chế độ trên máy.
    state.firebase = false;
    return initStore();
  }
  await new Promise((resolve) => {
    fb.onAuthStateChanged(fb.auth, (u) => {
      state.user = toUser(u);
      listenFavorites();
      state.ready = true;
      emit();
      resolve();
    });
  });
}

function listenFavorites() {
  unsubFav?.();
  unsubFav = null;
  state.favorites = new Map();
  if (!state.user || !fb) return;
  const col = fb.collection(fb.db, "users", state.user.uid, "favorites");
  unsubFav = fb.onSnapshot(
    col,
    (snap) => {
      const list = snap.docs.map((d) => {
        const t = d.get("addedAt", { serverTimestamps: "estimate" });
        return { id: d.id, name: d.get("name") || "", addedAt: t ? t.toMillis() : Date.now() };
      });
      state.favorites = new Map(list.sort((a, b) => b.addedAt - a.addedAt).map((f) => [f.id, f]));
      emit();
    },
    () => {},
  );
}

// ---------------- Đăng nhập ----------------

export async function signInGoogle() {
  if (!fb) throw new Error("no-firebase");
  const provider = new fb.GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  // Popup chạy được trên Safari. signInWithRedirect bị Safari chặn khi trang và Firebase khác tên miền.
  await fb.signInWithPopup(fb.auth, provider);
}

export async function signInGuest() {
  if (!fb) {
    state.user = { uid: "local", name: "Khách", email: "", photo: "", provider: "Trên máy này", isGuest: true };
    writeJson(LS.localUser, state.user);
    emit();
    return;
  }
  await fb.signInAnonymously(fb.auth);
}

/** Đăng xuất. Tài khoản Khách của Firebase không đăng nhập lại được nên xoá luôn cho khỏi để rác. */
export async function signOut() {
  if (!fb) {
    state.user = null;
    writeJson(LS.localUser, null);
    emit();
    return;
  }
  if (state.user?.isGuest) {
    await clearFavorites().catch(() => {});
    await fb.auth.currentUser?.delete().catch(() => {});
  }
  await fb.signOut(fb.auth);
}

/** Xoá tài khoản: xoá danh sách yêu thích rồi xoá tài khoản Firebase (giống nút Xoá tài khoản bên Android). */
export async function deleteAccount() {
  if (!fb) {
    state.favorites = new Map();
    writeJson(LS.localFav, []);
    return signOut();
  }
  const u = fb.auth.currentUser;
  if (!u) return;
  const last = Date.parse(u.metadata.lastSignInTime || "") || 0;
  if (!u.isAnonymous && Date.now() - last > 5 * 60 * 1000) {
    throw new Error("Vì bảo mật, bạn cần đăng xuất rồi đăng nhập lại, sau đó xoá tài khoản trong vòng 5 phút.");
  }
  await clearFavorites();
  try {
    await u.delete();
  } catch (e) {
    if (e.code === "auth/requires-recent-login") {
      throw new Error("Vì bảo mật, bạn cần đăng xuất rồi đăng nhập lại, sau đó xoá tài khoản trong vòng 5 phút.");
    }
    throw e;
  }
}

async function clearFavorites() {
  if (!fb || !state.user) return;
  const col = fb.collection(fb.db, "users", state.user.uid, "favorites");
  const snap = await fb.getDocs(col);
  await Promise.all(snap.docs.map((d) => fb.deleteDoc(d.ref)));
}

// ---------------- Yêu thích ----------------

export function isFavorite(id) {
  return state.favorites.has(id);
}

export async function setFavorite(place, liked) {
  if (!state.user) throw new Error("not-signed-in");
  if (!fb) {
    if (liked) state.favorites = new Map([[place.id, { id: place.id, name: place.name, addedAt: Date.now() }], ...state.favorites]);
    else state.favorites.delete(place.id);
    writeJson(LS.localFav, [...state.favorites.values()]);
    emit();
    return;
  }
  const ref = fb.doc(fb.db, "users", state.user.uid, "favorites", place.id);
  if (liked) await fb.setDoc(ref, { name: (place.name || "").slice(0, 200), addedAt: fb.serverTimestamp() });
  else await fb.deleteDoc(ref);
}
