# M3 Camera và Calendar ảnh — mã nguồn, chưa build

> **Cập nhật source 30/12/2026 — T13:** user chọn giữ cả Tuần/Tháng. Các ghi chú lịch chỉ tháng bên dưới là lịch sử. Bản mới chưa compile/kiểm thử Android; backlog nghiệm thu nằm trong [KINETRA_EXECUTION_PLAN.md](../KINETRA_EXECUTION_PLAN.md).

## Calendar Tuần / Tháng — thay đổi mới

- Nút Tuần/Tháng đặt ngay trong Calendar, ghi nhớ trong settings của namespace account; lần đầu mặc định Tuần. Giữ ngày chọn khi chuyển chế độ; Hôm nay và tiêu đề chọn năm vẫn hoạt động. Mũi tên chuyển đúng tuần hoặc tháng tương ứng.
- Tuần là T2–CN, gồm đủ ngày giao tháng/giao năm, ảnh bìa ô vuông hai cột. Chế độ đơn giản vẫn là một hàng bảy ngày; tháng giữ lưới bảy cột. Ngày không có ảnh hiện placeholder, dữ liệu đang tải dùng nhãn loading.
- Ảnh tuần đọc thumbnail JPEG có sẵn ở kích thước tối đa 640 px (không giảm mẫu 4 lần như ô tháng khoảng 160 px); không đọc ảnh gốc toàn độ phân giải. Chỉ tối đa bảy ảnh bìa tuần dùng đường đọc lớn này, các gallery/tháng giữ mặc định cũ. Cần đo bộ nhớ/scroll trên thiết bị.
- Bìa, media permission, phân nhóm theo timezone buổi tập và lọc môn vẫn do Rust quyết định. Adapter tuần đọc metadata từ 1–2 `calendarMonth`, lấy đúng ngày cần hiển thị, gọi `summarizeDashboard` Rust cho tổng kỳ. Đọc hai tháng tuần tự; không có snapshot giao dịch chung cho cả hai tháng, cần xác minh refresh khi có ghi đồng thời. Không đổi database/schema/API Rust.
- Tổng cuối trang và kỳ mặc định khi mở Recap khớp Tuần/Tháng đang xem; album/gallery chọn ngày vẫn dùng metadata thuộc kỳ đã tải.
- Kiểm tra: **6 JVM geometry tests và 11 Rust analytics tests pass**; Kotlin syntax **77 files/0 errors**, XML/resource/EN–VI và diff check. JVM geometry tests được compile/chạy riêng trong `/tmp`, không Gradle/app. Chưa chạy Compose, SDK, binding/native mới hay device; không build APK. Cần thử hai theme/ngôn ngữ, 360/412 dp/font lớn, đổi kỳ/lọc nhanh, giao tháng/năm, cover ảnh/video và preference sau mở lại.


**Cập nhật sau triển khai:** M3/M5 đã build debug thành công; không chạy test/lint hoặc thử trên máy. Luồng popup quyền được sửa sau build và chưa biên dịch lại. Các ghi chú kiểm tra tĩnh/chưa build bên dưới ghi tại thời điểm trước lần build chung. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Cập nhật tiếp: nguồn Story/chia sẻ/widget/recap ở [SHARING_WIDGET_RECAP.md](SHARING_WIDGET_RECAP.md), core hiện dùng schema v6 (chỉ số cơ thể); phần sharing trước đó thêm schema v5. Các ghi chú schema v4 bên dưới mô tả phần được thêm trong M3.

Yêu cầu: mục 3.2 và mốc M3 trong Kinetra_Plan.md. Quy tắc mới của người dùng thay AutoPause trong plan: **chỉ người dùng dừng tracking**. Các thay đổi được giữ trong workspace; chưa commit/push đợt này. Không build APK theo AGENTS.md cho đến khi có yêu cầu.

## Luồng đã nối

- Nút camera trong Live mở CameraActivity tường minh, không exported. Chỉ phiên còn hoạt động và có quyền chụp mới mở CameraX; kiểm tra lại khi bấm Chụp/Quay. Không có picker Gallery, nhận share từ ngoài hoặc thêm media sau Finish.
- Xin camera khi người dùng chọn cấp quyền. Âm thanh video tắt mặc định; chỉ xin microphone khi người dùng bật. Không cần quyền đọc thư viện hay bộ nhớ dùng chung. Camera là phần cứng tùy chọn; thiết bị không có camera vẫn tập được.
- Camera trước/sau, zoom trong giới hạn thiết bị, flash ảnh/torch video nếu có. Bind Preview + ImageCapture hoặc Preview + VideoCapture theo chế độ để tránh tổ hợp ba use case không được hỗ trợ trên một số máy. Theme lấy cùng thiết lập sáng/tối của app.
- Video MP4 thật qua CameraX Recorder, ưu tiên HD và hạ chất lượng theo phần cứng; âm thanh khi được cấp quyền. Giới hạn 512 MiB/lần có giải thích trên UI. Rời màn hình hoặc app ra nền sẽ dừng quay, finalize tệp nếu hợp lệ; không dừng GPS.
- GPS/timer vẫn do TrackingService quản lý, camera không gọi Pause/Resume và không tạo nguồn vị trí thứ hai.
- Mỗi lần chụp/quay có reservation ở Rust: ID, session ID, thời điểm bắt đầu chụp/quay, quãng đường, tọa độ khi fix Good và còn mới ≤5 giây. Không đủ GPS vẫn được chụp, tọa độ để trống. Không dùng tọa độ cũ để đoán vị trí ảnh.
- Tệp gốc nằm ở filesDir/session-media/local-owner/{mediaId}; không ghi đường dẫn hoặc tọa độ vào log, không gửi lên server. CameraX không nhận EXIF Location. Ảnh hiển thị chuẩn hóa đủ tám orientation EXIF; thumbnail JPEG riêng không mang metadata vị trí.
- Metadata pending không xuất hiện trong album. Hoàn tất tệp rồi mới đánh dấu ready. Callback của video đã được đặt trước Finish có thể hoàn tất sau Finish, nhưng không thể đặt thêm capture mới sau khi kết thúc. Discard chặn finalization và dọn tệp; pending bị gián đoạn được dọn khi mở app lại.
- Thumbnail tạo ngoài UI thread; tệp video không nạp toàn bộ vào RAM. Ảnh gốc xem ở độ phân giải giới hạn 2048px; thumbnail đọc giảm mẫu khoảng 160px. Không xóa bản gốc chỉ vì thumbnail không tạo được.
- Lịch tháng/năm, về hôm nay, đổi lịch ảnh/đơn giản và lọc môn. Ngày có nhiều buổi được hiển thị thành các card riêng theo giờ; phân ngày bằng thời điểm bắt đầu và timezone đã lưu của từng buổi. Buổi qua nửa đêm thuộc ngày bắt đầu.
- Chi tiết giữ tuyến/chỉ số/split hiện có, thêm gallery, album đủ tệp, note và cover. Chỉ đặt cover bằng ảnh Photo ready thuộc chính buổi đó. Thời gian/tọa độ gốc không có trường chỉnh sửa.
- Bấm thumbnail hoặc marker trên ảnh tuyến để mở đúng tệp; viewer có trước/sau, ảnh thật và Media3 PlayerView cho video thật. Pause player khi app ra nền, release khi đóng/đổi video. Tệp mất/lỗi có thông báo.
- Marker trên ảnh bản đồ dùng tọa độ viewport được ghi cùng snapshot và phép chiếu Mercator, tôn trọng letterbox ContentScale.Fit. Khi chưa có ảnh, marker dùng cùng phép căn tuyến với Canvas fallback. Không khởi tạo MapView/tải mạng khi duyệt Calendar hoặc chi tiết đã lưu.

## Đối chiếu HTML

Đã đọc trực tiếp Kinetra_UI.html, không sửa tài nguyên gốc:

| HTML | Native tương ứng |
|---|---|
| calendar(), .cal | Lịch T2–CN, gap 5dp, card padding 13/10dp, chuyển tháng, chọn năm từ tiêu đề |
| .day / .day.photo / .day.active | Ô cao 48dp (touch target native), bo 11dp, ảnh nền kèm gradient, số ngày góc trên, km ở chân, viền chọn xanh 2.5dp |
| calendar() selected-day cards | Tiêu đề ngày/số buổi; icon môn, giờ, summary, gallery từng buổi; tổng tháng ở cuối |
| gallery(), .gallery | Tối đa ba ô đầu cao 78dp, gap 6dp, bo 12dp, +N trên ô thứ ba, mở album đầy đủ |
| photo(), .sheet article | Khung viewer đặt ở đáy, tối đa 90% màn hình, bo góc trên 26dp, ảnh/video, số thứ tự và trước/sau |
| Tracking controls camera button | Nút camera 53dp hiện có chuyển sang Activity native; tracking không bị dừng |
| Font, blue actions, cards, dark/light | Dùng lại KinetraTheme, Be Vietnam Pro và bộ Lucide đã trích từ HTML |

HTML camera và video chỉ mô phỏng; bản native dùng preview/codec thật, không giữ ảnh mẫu hay video 8 giây giả. Các nút Chèn kết quả, export Story, share nhiều tệp và recap đã được nối tiếp bằng nguồn M5b/M5c; vẫn chưa build. Không dùng nút mô phỏng hoặc video giả.

## Quyền truy cập và dữ liệu

Schema v4 thêm journal_access, journal_grants, media và journal_notes; migration giữ bảng activities/gps_points và dữ liệu cũ, chạy lặp an toàn. Trial local-owner tính từ buổi đầu (dữ liệu cũ lấy MIN started_utc_ms), 72 giờ. Lưu mốc UTC lớn nhất đã thấy để việc chỉnh lùi đồng hồ không mở lại trial. Grant được chốt lúc Start để buổi đủ quyền có thể chụp/quay và hoàn tất sau khi qua hạn; buổi tiếp theo bị khóa.

Đây là nền trial cục bộ cho MVP, **chưa phải entitlement đã xác thực với server**. Chưa có Billing/Paid/Family, đồng bộ thời gian hoặc cơ chế chống reset trial khi gỡ app; cần giải quyết ở M5. Không có đường tự bật Premium trong release.

Core kiểm tra ownership và quyền khi lấy journal history/media/note, thumbnail và original. Hết quyền thì lịch giới thiệu không lộ ảnh, metadata nhật ký hoặc bitmap; viewer đóng và player được release. Lịch sử cơ bản vẫn Free. Không xóa dữ liệu vì hết trial. Camera/viewer và màn nhật ký được bảo vệ ảnh chụp recents; app nhắc dữ liệu riêng trên thiết bị sẽ mất khi gỡ app. Quản lý xuất bản sao/xóa media và chia sẻ an toàn chưa thuộc thay đổi này.

## Kiểm tra đã làm

- Kotlin PSI parser: 23 file, 0 lỗi cú pháp, **không phân giải kiểu, không compile hoặc chạy app**.
- Rustfmt/parser cho model, core, journal và test mới.
- SQL migration trích từ nguồn đã thực thi hai lần trên SQLite tạm, giữ nguyên các hoạt động giả phục vụ kiểm tra và cấp grant đúng ranh giới 72 giờ. Không chạm database người dùng.
- Manifest XML hợp lệ, các drawable được tham chiếu đều có tệp, git diff --check đạt.
- Viết 8 test Rust: tách media hai phiên, GPS gần thời điểm chụp, pending/video sau Finish, discard, trial boundary/clock rollback, owner isolation/persistence, path safety và cover/notes. Viết 4 test JVM: lịch nhuận, tháng sáu hàng, vị trí marker trên ảnh letterbox và fallback. **Chưa chạy các test này.**

## Còn phải xác minh khi được yêu cầu build

1. Resolve CameraX 1.4.2, Media3 1.5.1 và phụ thuộc; sinh lại UniFFI cho schema/API mới; biên dịch, test, lint và cập nhật inventory/notice/SBOM. Không dùng kết quả 25 test của APK cũ để suy ra M3 đã pass.
2. Điện thoại thật: từ chối/thu hồi camera/microphone, không có camera trước/flash, đổi hướng, zoom, quay khi khóa màn hình/ra nền, video có/không âm thanh, file limit, hết bộ nhớ, tệp mất, process death.
3. Chụp/quay trong khi GPS yếu/mất mạng và khi đã Pause thủ công; bảo đảm tuyến/time không bị camera điều khiển.
4. Hai buổi cùng ngày có cả ảnh/video; chọn cover không lẫn buổi; lịch nhuận/không tập/qua nửa đêm; chuyển tháng/năm/môn; marker mở đúng media.
5. 71h59m/đúng 72h, qua hạn giữa buổi, qua hạn khi đang mở album/video, direct API/Activity, cache/recents, khôi phục dữ liệu cũ và không rò ảnh khi Free.
6. So ảnh native sáng/tối với HTML ở 360/412dp. Các số kích thước trên mới đối chiếu nguồn; chưa có ảnh native M3 để chứng minh khớp hình.
7. Đo camera preview latency, PSS, pin và hiệu năng lịch nhiều tháng/album lớn. Chưa chốt đạt các ngân sách hiệu năng của plan.

Nguồn API: https://developer.android.com/media/camera/camerax/take-photo ; https://developer.android.com/media/camera/camerax/video-capture ; https://developer.android.com/jetpack/androidx/releases/camera .


### Review 30/12 — xem và xóa trong buổi tập

LiveScreen có gallery khoảnh khắc đã xác nhận, refresh theo mediaRevision. Dùng cùng SessionMediaViewer hỗ trợ ảnh/video và next/previous, không cần lưu/kết thúc workout. Không mở ShareStudio cho buổi chưa lưu; không thay đổi tracking phase khi xem. Controls locked thì gallery ẩn. Xóa mở xác nhận sau khi đóng viewer/player; Rust delete_active_media chỉ cho ready media đúng owner/session còn active, transaction xóa metadata/story layout và bỏ cover; Android xóa original/thumbnail, báo lỗi nếu file cleanup thất bại. Nếu app bị kill giữa DB commit và file cleanup, file mồ côi có thể còn trên máy; chưa có durable cleanup queue cho ca này.

Nút chụp photo viền xanh #1263FA, stroke2dp (video giữ đỏ). 15 Rust journal +23 session tests pass; Kotlin PSI81/0, XML/resources/diff pass. Chưa compile Android/sinh bindings mới/build APK hoặc test thiết bị. Cần kiểm tra foreground GPS/timer/audio, video lifecycle, capture return, delete/error và quyền trial thực tế.


Build15:54: live gallery/delete API và shutter xanh đã compile/đóng gói trong APK; Rust journal/session hồi quy nằm trong65tests workspace pass. Chưa thực hiện capture/playback/delete trên điện thoại, không coi APK pass là nghiệm thu toàn bộ M3.
