# Bật vị trí khi mở app và GPS trước Start — 29/12/2026

> Cập nhật source 30/12/2026: preview và service đã chuyển sang adapter Fused Location có GPS dự phòng; giữ vị trí cuối, tween marker/camera và vòng sai số. Các mô tả `GPS_PROVIDER` đơn lẻ/listener cũ bên dưới là lịch sử. Xem [GPS_LOCATION_REVIEW.md](GPS_LOCATION_REVIEW.md) cho source và bằng chứng mới; chưa build/kiểm thử Android thay đổi này.


**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Trạng thái: đã nối nguồn; **chưa compile/build/test**. APK 10:05 ngày 29/12 chưa chứa phần này hoặc các sửa sau build trước đó.

## Popup vào app

- MainActivity đợi app ready, Activity RESUMED và đợt popup quyền runtime lần đầu kết thúc. Nếu công tắc vị trí/GPS đang tắt, hiện dialog Việt/Anh Bật vị trí / Để sau; không hiện nếu vị trí đã bật.
- Bật vị trí mở `Settings.ACTION_LOCATION_SOURCE_SETTINGS`, dự phòng màn Settings chung nếu intent không khả dụng. Không tự thay công tắc hệ thống. Quay về cập nhật trạng thái vị trí/quyền.
- Đánh dấu đã hỏi trong vòng đời MainActivity và lưu qua recreation. Để sau hoặc quay về từ Settings mà chưa bật không tạo vòng popup. Có thể mở lại từ chip trạng thái trong Record. Không thêm screen onboarding hoặc quyền background location/storage.
- Quyền chính xác là việc riêng với công tắc GPS: chip thiếu quyền mở runtime request hiện có; nếu bị chặn hỏi lại, mở App info để người dùng cấp quyền. Không tạo buổi tập khi chỉ xin quyền cho preview.

## GPS và bản đồ màn chuẩn bị

- Record dùng RouteMap thật theo theme, thay khung hẹn sau Start. SetupLocationController lấy GPS_PROVIDER trong lúc màn setup hiện và Activity RESUMED, chưa có phiên hiện tại. Không chạy GPS preview ở Home/Calendar/History/Offline Manager hay khi app nền/tắt màn hình.
- Hiển thị Searching/Good/Weak/Lost/Location off/Permission required/Unavailable và sai số mét. Chỉ dùng fix có tọa độ/sai số hợp lệ, age monotonic 0–15 giây; không dùng cache cũ để giả GPS tốt. Ngưỡng Good ≤10 m; yếu vẫn có vị trí, không tự tạo tuyến/đếm khoảng cách.
- Bản đồ preview nhận tối đa **một** điểm hiện tại, không tích lũy hành trình. Controller không mở SQLite/core, gọi ingest, tạo trial/session hay thông báo ghi buổi tập. GPS vệ tinh độc lập mạng; chỉ tiles online cần kết nối hoặc vùng đã tải.
- Lắng nghe provider changes và kiểm tra khi resume/quay lại Settings/quyền, cập nhật stale status mỗi giây trong foreground. Thu hồi quyền giữa chừng dừng riêng preview và đưa về trạng thái cần quyền, không crash.
- Khi user bấm Start và quyền đã đủ, dừng preview trước countdown; Hủy countdown bật lại preview theo lifecycle. Dừng lần nữa trước gửi Start. Guard quyền sở hữu GPS của tracking service ngăn preview đăng ký lại trong khoảng chờ core xác nhận Start. Khi đã có phiên, foreground tracking service là nguồn GPS duy nhất và vẫn ghi khi app ra nền theo luồng cũ.
- Preview không can thiệp Pause/Resume/Finish. GPS yếu/tắt/mạng yếu không tự Pause buổi đã bắt đầu. Thiếu GPS provider khi Start báo lỗi vị trí thay vì làm crash; timer/service vẫn giữ phiên.

## Kiểm tra

- Kotlin PSI **54 file / 0 lỗi parse**, không phân giải kiểu/compile; 421 mục EN/VI khớp, XML/reference/placeholder và diff check đạt.
- Đối chiếu LocationListener trong Android SDK 36 cục bộ. Thêm 3 ca policy cho cache stale/future, quality threshold và fix hỏng, **chưa chạy**.
- Cần thử sau build: cold launch GPS off với quyền đã cấp/chưa cấp; Để sau, Settings bật/không bật, xoay app; precise/approximate/deny vĩnh viễn; GPS trước Start không sinh session; hủy countdown; Start nhường listener; Home/tắt màn hình dừng preview nhưng không dừng buổi đã ghi; mất mạng/tiles fallback; quay về sau 15 giây không dùng vị trí cũ làm hiện tại.

Nguồn API: https://developer.android.com/reference/android/provider/Settings#ACTION_LOCATION_SOURCE_SETTINGS ; https://developer.android.com/develop/sensors-and-location/location/permissions ; https://developer.android.com/reference/android/location/LocationManager .
