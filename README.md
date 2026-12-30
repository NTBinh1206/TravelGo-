# TravelGo - Ứng dụng gợi ý điểm du lịch và lộ trình thông minh

Đồ án môn Lập trình thiết bị di động (UTH). Ứng dụng Android lấy vị trí người dùng, gợi ý điểm du lịch và quán ăn uống xung quanh, rồi sắp xếp lộ trình tối ưu qua tối đa 5 điểm.

**Dùng trên iPhone:** mở bản web `docs/app` (GitHub Pages, đường dẫn `…/TravelGo-/app/`) bằng Safari → Chia sẻ → Thêm vào MH chính. Bản web dùng cùng bộ dữ liệu, cùng thuật toán lộ trình và cùng Firebase với app Android.

**Tải bản cài (APK):** [Releases](https://github.com/NTBinh1206/TravelGo-/releases/latest) → tải file `.apk` ở mục Assets → mở trên điện thoại Android 7.0 trở lên, cho phép "Cài ứng dụng không rõ nguồn gốc".

## Chức năng

- Đăng nhập bằng Google hoặc Khách (ẩn danh); xem thông tin ở màn Cá nhân.
- Lấy vị trí GPS, đổi ra tên tỉnh; chọn tay 1 trong 34 tỉnh thành nếu từ chối quyền hoặc GPS tắt.
- Trang chủ, Khám phá, Gần bạn, Tìm kiếm: 2.886 điểm du lịch toàn Việt Nam (OpenStreetMap + Wikipedia), lọc theo loại, tìm không dấu. Bấm Điểm đến nổi bật để đổi vị trí sang thành phố đó.
- Chi tiết địa điểm: ảnh, khoảng cách, thời gian tham quan, giới thiệu Wikipedia, mở Google Maps, chỉ đường.
- Yêu thích: thả tim lưu theo tài khoản trên Cloud Firestore, đăng nhập máy khác vẫn thấy. Xem lại ở Cá nhân → Địa điểm yêu thích (mới thả tim ở trên, bỏ tim ngay trên danh sách).
- Vị trí tự chọn (tỉnh thành, điểm đến nổi bật) được giữ khi mở lại app, chỉ đổi khi bấm "Dùng vị trí hiện tại". Ở ngoài Việt Nam thì Trang chủ nhắc chọn tỉnh thành.
- Tài khoản: tự xoá tài khoản trong app (Cá nhân → Xoá tài khoản). Khách đăng xuất được hỏi lại vì sẽ mất tài khoản Khách.
- Báo lỗi tải dữ liệu theo tình trạng mạng (mất mạng hay máy chủ bận), có mạng lại thì tự tải lại.
- Bản đồ ở Khám phá: các điểm đang lọc trên OpenStreetMap, chạm để xem và mở chi tiết.
- Gần bạn: 20 điểm gần nhất, chọn sẵn 5 điểm, chọn 2 đến 5 điểm để lên lộ trình.
- Ăn uống quanh bạn: 13.652 quán ăn, quán nước trong bán kính 2 km; chạm quán để mở Google Maps xem ảnh, đánh giá.
- Báo quán đã đóng cửa (Cloud Firestore): ẩn với người báo; đủ tài khoản Google báo (từ 2, quán nhiều người xem cần tới 5) thì quán được gắn nhãn "Có thể đã đóng cửa"; nút "Quán vẫn mở cửa"; tuỳ chọn gửi ghi chú lên OpenStreetMap.
- Chống báo sai: phải đứng cách quán dưới 200 m (GPS thật, không nhận vị trí giả), tài khoản dùng app từ 1 ngày, tối đa 5 lần báo hoặc xác nhận trong 24 giờ. Tuổi tài khoản và số lượt do luật Firestore kiểm tra trên máy chủ.
- Lộ trình thông minh: tối đa 5 điểm, 3 chế độ (ngắn nhất, khứ hồi, ưu tiên điểm hay), quãng đường và thời gian theo đường bộ (OSRM), bản đồ osmdroid, mở Google Maps để dẫn đường.

## Bản web cho iPhone (`docs/app`)

- HTML, CSS, JavaScript thuần (ES module), không cần build. Có manifest và service worker nên thêm được vào Màn hình chính của iPhone, mở toàn màn hình như app.
- Logic chép từ bản Android: `js/route.js` (RouteFinder, OSRM), `js/data.js` (lọc Gần bạn, quán ăn trong 2 km, tìm không dấu, Wikipedia), `js/geo.js` (tỉnh thành, vị trí ngoài Việt Nam, thời gian tham quan). Dữ liệu là đúng hai file `places_vn.tsv`, `food_vn.tsv` của app.
- Bản đồ: Leaflet + ô bản đồ OpenStreetMap.
- Đăng nhập, yêu thích: điền cấu hình ứng dụng web của Firebase vào `js/config.js` thì có đăng nhập Google, Khách và yêu thích đồng bộ với app Android (cùng `users/{uid}/favorites`). Để trống thì chạy chế độ trên máy (Khách, yêu thích lưu trong trình duyệt). Nhớ thêm tên miền GitHub Pages vào Firebase Console → Authentication → Settings → Authorized domains.
- Chưa có trên bản web: báo quán đã đóng cửa (cần GPS liên tục và luật chống báo sai, vẫn chỉ có trên Android).
- Kiểm thử: `node --test web-tests/logic.test.mjs` (13 ca, chép từ unit test của bản Android).

## Công nghệ

Kotlin, Jetpack Compose, Material 3, Navigation Compose, MVVM (ViewModel + StateFlow), Firebase Authentication, Cloud Firestore, Credential Manager, Fused Location Provider, OkHttp, Coil, osmdroid, OSRM, OpenStreetMap, Wikipedia.

## Chạy từ mã nguồn

1. Mở thư mục này bằng Android Studio, chờ Gradle Sync xong.
2. Tải `google-services.json` từ Firebase Console (dự án của nhóm) và đặt vào `app/`. File này không được đẩy lên GitHub.
3. Muốn đăng nhập Google trên máy mình: thêm SHA-1 của khoá debug (`./gradlew signingReport`) vào Firebase Console.
4. Luật Firestore nằm ở `firestore.rules`: dán vào Firebase Console → Firestore Database → Rules → Publish.
5. Chọn máy ảo hoặc điện thoại, bấm Run. Unit test: chuột phải thư mục `app/src/test` → Run Tests.

## Cấu trúc thư mục

```
app/src/main/java/com/travelgo/app/
├── MainActivity.kt
├── navigation/        Routes, NavHost
├── ui/theme/          Màu, font theo Figma
├── components/        PlaceCard, BottomTabBar, nút dùng chung
├── di/AppContainer.kt Tạo Repository dùng chung cho ViewModel
├── data/auth/         AuthRepository (Google, Khách)
├── data/location/     LocationProvider (GPS, tên tỉnh)
├── data/place/        Dữ liệu địa điểm, quán ăn, báo quán đóng cửa, ghi chú OSM
├── data/route/        OSRM (quãng đường đường bộ)
├── domain/route/      Thuật toán tìm lộ trình
└── ui/                auth, home, explore, food, profile, route (mỗi màn một ViewModel)
tools/                 Script tạo bộ dữ liệu từ OpenStreetMap
TravelGo/              Ảnh thiết kế Figma 8 màn hình
```

## Phân công

- Nguyễn Thế Bình (leader): khung ứng dụng, dùng firebase authentication, vị trí, chuyển sang MVVM, lấy dữ liệu địa điểm ăn uống, báo quán đóng cửa, OSRM , quản lý và kiểm tra toàn bộ mã nguồn , test UI/UX trên điện thoại thật.
- Nguyễn Thị Ngọc Tuyến: dữ liệu địa điểm, Trang chủ, Khám phá, Tìm kiếm, Gần bạn, Chi tiết địa điểm, Yêu thích, bản đồ Khám phá.
- Phùng Trung Tín: thuật toán và màn Lộ trình thông minh.

## Còn hạn chế

- Đã bỏ đăng nhập Facebook: muốn mở cho mọi người, Meta yêu cầu xác minh doanh nghiệp bằng giấy tờ pháp lý.
- Một số mạng ở Việt Nam chặn openstreetmap.org, khi đó không gửi được ghi chú OSM (báo cáo trong Firestore vẫn được lưu).

## Quy ước

- Mỗi người làm trên nhánh riêng, gộp vào `main` qua Pull Request; `main` chỉ chứa bản ổn định.
- Không đẩy `google-services.json`, `local.properties`, khoá ký ứng dụng lên GitHub.
