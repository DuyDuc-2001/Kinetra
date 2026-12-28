# Các sửa đổi đang chờ build chung

Theo yêu cầu của người dùng: chỉ sửa mã trong đợt review này. **Chưa biên dịch, chưa chạy test và chưa tạo APK cho các thay đổi bên dưới.** Các APK/ảnh/báo cáo kiểm thử cũ không chứng minh các sửa đổi này đã chạy trên thiết bị.

## Bản đồ nền

- Thêm MapLibre Native Android 13.8.1 và quyền Internet/network state.
- Dùng OpenFreeMap Positron/Dark cho bản đồ đường phố sáng/tối; đã kiểm tra hai URL style trả JSON hợp lệ. Không dùng API key, không tải hàng loạt tile công cộng OSM.
- Home, Record, Live và kết quả dùng component `StreetMap.kt`; tuyến vẽ bằng GeoJSON trên tọa độ địa lý, mỗi đoạn GPS riêng một LineString. Có marker đầu/cuối, kéo/phóng to và nút về tuyến. Camera giới hạn zoom để không phóng đại vài mét thành nét chiếm toàn màn hình.
- Khi khởi tạo/tải bản đồ lỗi, giữ chế độ vẽ tuyến GPS và nút thử lại; không thay đổi tracking service hoặc chờ mạng để bắt đầu tập.
- MapView theo lifecycle của màn hình, dừng renderer khi app ra nền; không bật nguồn GPS thứ hai. Panel Live đo chiều cao để không che credit bản đồ.
- Hiển thị credit/liên kết OSM và OpenMapTiles; giữ dialog attribution của SDK. Screenshot fixture chủ động tắt native renderer, nên ảnh fixture không dùng để xác minh bản đồ đường phố.
- Chưa có tải vùng offline, popup vùng ở lần tập thứ hai, quản lý dung lượng hoặc nghiệm thu GPU/16 KiB của SDK mới.

Nguồn đã đối chiếu: [MapLibre Android](https://maplibre.org/maplibre-native/android/examples/getting-started/), [OpenFreeMap quick start](https://openfreemap.org/quick_start/), [OpenFreeMap attribution/usage](https://openfreemap.org/). Provider nhận các yêu cầu tile theo vùng đang xem; app không gửi lịch sử hoặc toàn bộ tuyến GPS cho provider. Nguồn bản đồ công cộng không có SLA.

## Pause và thời gian

- Nguyên nhân trước sửa: Live/notification dùng `elapsedMs`, tức tổng thời gian kể từ Start, gồm cả Pause. Máy trạng thái đã ngừng cộng khoảng cách/moving time nhưng đồng hồ vẫn tăng.
- Thêm `activeMs` riêng cho thời gian tập: tăng ở Recording, dừng ở ManualPaused/AutoPaused. Live và notification dùng cùng counter này. Pause thủ công vẫn cần bấm Tiếp tục; GPS tốt trở lại hoặc di chuyển không tự hủy Pause.
- Tổng thời gian vẫn giữ riêng; tổng kết phân biệt Thời gian tập, Tổng thời gian, Di chuyển và Tạm dừng. Pace/calories không tăng vì thời gian Pause.
- Timer có thể chuyển AutoPaused ở ngưỡng 8 giây sau bằng chứng đứng yên còn mới, kể cả giữa hai callback GPS; không cộng quá mốc đó vào thời gian tập.
- Schema v3 giữ database/checkpoint cũ. Các phiên cũ không biết thời gian Pause chính xác giữ `activeMs = null`, hiển thị “—”; không tự tạo số liệu quá khứ. Lần build sau phải sinh lại UniFFI Kotlin để nhận field mới.

## Tuyến khi ngồi yên

- Nguyên nhân trước sửa: mẫu GPS hợp lệ nhưng tốc độ bằng 0 vẫn được thêm vào polyline; Canvas fit toàn bộ extent nhỏ nên jitter vài mét trông như một tuyến lớn, dù km và calories bằng 0.
- Với mẫu đứng yên, giữ marker đầu tiên nhưng không thêm từng điểm trôi vào tuyến. Khi chuyển động lại sau đoạn đứng yên, bắt đầu segment mới để không nối qua phần drift bị bỏ.
- UI xử lý tương thích các phiên cũ có cả distance/moving time bằng 0: chỉ hiển thị marker vị trí, giữ nguyên dữ liệu gốc trong SQLite.
- Quality “GPS tốt” hiện chỉ dùng cho accuracy ≤10 m; 10–35 m là yếu. Chỉ số này mô tả vị trí ước tính, không xác nhận người dùng đang chuyển động. Đây là ngưỡng ban đầu, cần hiệu chỉnh bằng trace thực địa.

## Kiểm tra đã làm và còn chờ

Đã đọc API/source đúng tag MapLibre, kiểm tra style JSON, kiểm tra XML manifest và chạy rustfmt (chỉ parse/format). Đã chuẩn bị 4 test geometry bản đồ và 5 test hồi quy Rust cho Pause, AutoPause timer, đứng yên, segment và checkpoint cũ; đã cập nhật test Kotlin–Rust cho active time. **Chưa chạy các test này theo yêu cầu không build.**

Lần người dùng yêu cầu build tiếp theo: resolve dependency/notice SDK mới, kiểm tra compile và sinh UniFFI, chạy toàn bộ test, thử style sáng/tối khi có/mất mạng, xác nhận Pause đứng đồng hồ trên UI/notification, ngồi yên 1–2 phút không sinh polyline, rồi thử đủ ba môn ngoài trời.

## Commit và CI

Repo đích do người dùng chỉ định: `DuyDuc-2001/Kinetra`, nhánh `main`. Dùng checkout riêng trong `.tools/publish` vì `.git` ở workspace là mount chỉ đọc. Không đưa `.tools`, SDK/JDK/NDK, cache, database, token, keystore, APK hoặc mã UniFFI sinh tự động lên repo.

Workflow chuyển sang `workflow_dispatch` để push mã trong đợt sửa **không tự chạy build APK trên GitHub**. Chỉ chạy khi người dùng yêu cầu build chung.
