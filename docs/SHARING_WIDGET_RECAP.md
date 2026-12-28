# Story Editor, chia sẻ, widget và recap — nguồn M5b/M5c

**Cập nhật sau triển khai:** M3/M5 đã build debug thành công; không chạy test/lint hoặc thử trên máy. Luồng popup quyền được sửa sau build và chưa biên dịch lại. Các ghi chú kiểm tra tĩnh/chưa build bên dưới ghi tại thời điểm trước lần build chung. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

**Chưa compile, chạy test, sinh UniFFI hoặc build APK cho thay đổi này.** Chỉ kiểm tra tĩnh theo AGENTS.md. APK debug đang có từ lần build trước không chứa M3/M5b/M5c. Công việc đang ở workspace, chưa commit/push đợt mới.

## Điểm vào và đối chiếu HTML

- Ảnh/video từ Lịch hoặc chi tiết → viewer → **Chèn kết quả**. Mở ShareStudioActivity nội bộ, giữ cửa sổ dạng sheet nền trong suốt, bo góc trên 26dp; có trước/sau theo media và đóng để quay về. Story Editor giữ kiểu preview 9:16, bo 17dp, kích thước tối đa 248dp/432dp theo `photo()` và `.storyBox` của HTML.
- Calendar có nút chia sẻ trên tiêu đề. Bộ chọn ngày/tháng, lưới 3 cột, ô bo 12dp, gap 6dp, thứ tự chọn, ngày và thời lượng video bám `shareMedia()`/`.mediaGrid`. Không có đường nhập Gallery vào buổi tập.
- Lịch và Thống kê → **Tạo ảnh tổng kết tuần / tháng**. Bố cục kỳ, chọn buổi, preview 4:5, thanh cỡ 60–135%, nguồn nền Lịch/Gallery, phân trang và nút đặt lại bám `recap()`/`drawRC()`.
- Cá nhân → **Widget màn hình chính** yêu cầu launcher ghim widget nếu hỗ trợ, hoặc hướng dẫn thêm từ launcher. Card dùng mark/wordmark gốc trên nền trắng, màu navy/blue, tổng 7 ngày, mục tiêu thực và ba môn như `widget()`; không giữ dữ liệu mẫu 35km.
- Canvas dùng lại Be Vietnam Pro gốc và VectorDrawable wordmark, giữ đúng tỷ lệ; không gõ lại wordmark. Không chuyển ảnh/video/GPS mô phỏng của HTML sang release.

Các kích thước được đối chiếu nguồn HTML, **chưa có ảnh native mới hoặc phép so pixel với file xuất**. Phần camera/photo viewer của M3 vẫn là luồng native; Story mở bước chỉnh sửa riêng. Không dùng video 8 giây giả hoặc ảnh tĩnh thay video thật.

## Story và chuẩn hóa tuyến

`ShareCanvas` là renderer chung cho preview Compose, bitmap PNG và overlay video. Cùng `FrameSize`, `StoryLayout`, phép clamp và gesture dùng ở preview/export. Preview vẽ trực tiếp, không tạo bitmap mới ở mỗi bước kéo.

- Chỉ km, pace phút/km, thời gian di chuyển, nét GPS và logo. Không có tốc độ/độ cao/kcal. Đạp xe vẫn dùng pace. `formatPace` làm tròn giây trước khi tách phút/giây.
- Rust trả snapshot của toàn buổi **Saved**; không lấy chỉ số tại thời điểm chụp. Sử dụng moving_ms cho pace/thời gian như mục 3.5.
- Kéo X/Y, pinch quanh tâm cử chỉ, slider 40–180%, đặt lại, clamp cả hộp vào khung. Lưu enabled/centerX/centerY/scale theo mediaId và tỷ lệ tối giản (720×1280 và 1080×1920 cùng khóa 9:16). Lưu khi dừng thao tác, đóng hoặc xuất; tránh ghi đè bố cục bằng giá trị mặc định khi chưa load xong.
- Ảnh hỗ trợ 9:16 (1080×1920), 1:1, 4:5 và 16:9. Video mặc định lấy khung thực sau rotation metadata; đổi tỷ lệ là lựa chọn crop rõ ràng của người dùng.
- Video dùng Media3 Transformer 1.5.1, Presentation crop, BitmapOverlay, H.264 và âm thanh gốc nếu có. Không đặt clipping/thời lượng giả, không bỏ audio. Player preview dùng TextureView, crop/clip theo cùng khung. Native codec có thể không hỗ trợ đầu vào/khung; cần kiểm tra thật, lỗi không chuyển sang xuất ảnh thay video.
- Rust đơn giản hóa từng segment bằng Douglas–Peucker 2m, chuẩn hóa giữ tỷ lệ. Mẫu không hợp lệ tạo đoạn mới, không nối qua khoảng GPS mất; tuyến dưới 1m/không có GPS không tạo đường giả. Tùy chọn ẩn đầu/cuối loại 100m đầu và cuối tính theo chiều dài các cạnh ghi được; không tính cạnh qua gap. Tuyến quá ngắn bị ẩn hết. Đây không phải mặt nạ hình tròn địa lý quanh nhà.
- Có xuất riêng nét GPS PNG nền trong suốt, không nhúng tọa độ/map tile. Không tải bản đồ khi chỉnh sửa hoặc xuất.

## Chia sẻ và xuất nền

- Chọn một/nhiều JPG, MP4 hoặc nhóm hỗn hợp, mặc định ngày đang chọn nếu có media, nếu không thì tháng. Thu hẹp phạm vi loại các mục ngoài phạm vi khỏi selection; thứ tự chọn được giữ. Giới hạn 200 tệp mỗi nhóm được báo rõ, không âm thầm bỏ mục.
- Bản sao gốc không tự chèn kết quả. JPG stream sang bản sao rồi xóa mọi TAG_GPS, XMP, MakerNote, UserComment và ImageDescription; giữ orientation để ảnh không xoay sai. MP4 remux từng sample của audio/video, giữ rotation; không copy global location hoặc metadata tracks. Video Story cũng remux lần cuối sau Transformer. Nguồn camera của app là nguồn duy nhất của session media.
- Tệp gốc, thời gian và vị trí lưu trong DB không bị sửa. Export worker chỉ đọc nguồn đã kiểm tra ownership/quyền; không nhận file path/URI nguồn tùy ý từ intent ngoài.
- WorkManager 2.10.0 chạy tác vụ có foreground notification riêng, tiến độ, hủy, kết quả và thử lại. Khai báo dataSync/mediaProcessing và quyền phù hợp SDK. Semaphore giới hạn một lượt render/remux nặng; xuất recap từng trang để giới hạn RAM. Android 16 vẫn có quota và giới hạn hệ thống; chưa đo latency hoặc hứa tác vụ chạy ngay.
- Core đọc phục vụ export dùng kết nối SQLite WAL/dispatcher riêng để không giữ hàng đợi sự kiện GPS trong lúc đọc/đơn giản hóa tuyến cũ. Mốc trial last_seen dùng MAX trong SQL để không giảm khi có nhiều kết nối.
- Kiểm tra trial/quyền ở cửa vào, trước enqueue, trong worker, trước công bố kết quả và trước chia sẻ/lưu bản sao. Chủ hiện tại phải trùng owner của job. Hết quyền thì hủy/fail bản xuất đang xử lý, không đụng bản gốc; bản đã được người dùng xuất ra ngoài app nằm ngoài khóa.
- ACTION_SEND cho một file, ACTION_SEND_MULTIPLE cho nhiều file; MIME image/jpeg, image/png, video/mp4, image/* hoặc */* theo nhóm; content URI qua FileProvider, ClipData, FLAG_GRANT_READ_URI_PERMISSION. Không gửi tọa độ, note, avatar hoặc file JSON kèm theo. Chỉ mở Sharesheet cho người dùng chọn ứng dụng; không tự đăng bài.
- FileProvider chỉ ánh xạ cache/outgoing, không mở media gốc, DB hoặc nền Gallery. ExportActivity cho lưu bản sao qua thư mục do người dùng chọn bằng SAF; stream từng tệp, hủy tệp đang ghi dở khi lỗi, báo số lượng đã lưu.
- Dọn file tạm sau 48 giờ không sử dụng, kiểm tra để bỏ qua worker đang chờ/chạy, thu hồi URI grant khi dọn. Cache vẫn có thể bị OS thu hồi sớm; bản gốc luôn giữ. Có hook cancelAndClear cho tích hợp đổi tài khoản sau này; app hiện chỉ local-owner, chưa có luồng đăng nhập/đổi account production.

## Recap nhiều buổi và nhiều trang

- Tuần T2–CN hoặc tháng lịch, chuyển kỳ qua tháng/năm, về kỳ hiện tại, chọn tất cả/bỏ chọn/từng buổi. Core nhận range ngày và ID phiên, kiểm tra owner, ngày địa phương theo timezone đã lưu, loại ID trùng, sắp thứ tự ổn định. chrono/chrono-tz xử lý IANA/DST; timezone không nhận diện được trả lỗi thay vì xếp sai ngày.
- Tổng km/moving time/số buổi theo toàn lựa chọn, không chỉ trang đang xem. Tối đa 12 cụm/trang; không âm thầm bỏ buổi. Mỗi cụm có ngày, môn, km, pace, moving time, tuyến riêng. Không có GPS thì không vẽ nét.
- Kéo từng cụm, scale chung 60–135%, đặt lại; lưu vị trí chuẩn hóa theo period/activity/page/4:5, giữ vùng tiêu đề và logo ở chân. Layout tính từ cùng model cho preview/export. Nếu chồng lấn thì cảnh báo và khóa xuất trang bị ảnh hưởng hoặc xuất tất cả cho đến khi sửa.
- Nền mặc định navy hoặc ảnh từ Calendar của owner hoặc Photo Picker hệ thống. Nền Gallery được sao chép/giảm mẫu/chuẩn hóa orientation/encode JPEG mới, không nhập vào album và không tăng số buổi. Hủy/giải mã lỗi giữ nền trước. Không có permission quét thư viện, không gửi nền lên server.
- PNG 1440×1800, xuất trang hiện tại hoặc tất cả. Mỗi trang có chỉ số trang; tiến độ và kết quả báo số trang đã xuất. Render từng trang, giữ thứ tự file trong Sharesheet/SAF.

## Widget

- RemoteViews/AppWidgetProvider, tổng km, số buổi, active time của bảy ngày địa phương gồm hôm nay. Legacy thiếu active_ms hiện “—”. Goal từ settings.weeklyGoalKm, không mặc định 35km; chưa có goal thì ẩn progress và báo chưa đặt.
- Ba môn mở MainActivity Record theo môn. Nếu có phiên hiện tại chỉ mở lại; không gửi START, không bỏ qua quyền GPS và không tự Resume. PendingIntent tường minh, bất biến; widget không đăng ký location.
- Refresh khi init app, Start, Finish/Discard, đổi goal, ngày/giờ/timezone và chu kỳ launcher 30 phút. Chưa có API/UI xóa buổi Saved hoặc đổi account; các luồng đó khi thêm phải gọi update và cancelAndClear theo owner.

## Lưu trữ, dependency và kiểm tra

Schema v5 thêm story_layouts/recap_positions, giữ dữ liệu v3/v4. Migration được thử chạy lặp trên SQLite tạm. Cargo.lock thêm chrono 0.4.41/chrono-tz 0.10.4 và phụ thuộc; giữ thiserror cũ. `cargo generate-lockfile`/metadata chỉ cập nhật dependency, không build. Android thêm Transformer/Effect cùng Media3 1.5.1 đang dùng và WorkManager 2.10.0; chưa resolve AAR/compile hoặc cập nhật SBOM đầy đủ. Điều kiện review license/release của plan vẫn giữ.

Đã kiểm tra:

- Kotlin PSI: 35 file, không lỗi cú pháp; **không type-check/compile**.
- XML của main source, drawable references, giới hạn đường FileProvider, SQL migration v4/v5 lặp trên SQLite tạm, rustfmt/parser, Cargo metadata --locked --no-deps --offline, git diff --check.
- Viết thêm 8 test Rust (3 unit hình học + 5 integration share/recap/layout/quyền) và 8 test JVM (gesture/clamp, tỷ lệ, 25 buổi/3 trang, overlap, tuần qua năm/tháng nhuận, widget/goal, giới hạn export). **Chưa chạy.** Test M3 và sửa GPS trước đó cũng chưa chạy lại.

Còn chờ khi được yêu cầu build:

1. Resolve dependency, sinh UniFFI, biên dịch, test/lint, kiểm tra native 16KiB, license/notice/SBOM. Báo cáo APK 25 test cũ không áp dụng mã này.
2. So preview với PNG/video output, đủ hướng ảnh/rotation video, âm thanh, thời lượng, pinch hai ngón, kéo bốn mép, scale cực trị và mở lại state.
3. Một/nhiều ảnh/video/hỗn hợp qua các ứng dụng nhận, permission URI, ClipData, hủy Sharesheet, SAF từ chối/đầy đĩa/file mất/cache bị thu hồi; đối chiếu metadata thực tế không còn vị trí và không đổi hash bản gốc.
4. 13/25 buổi nhiều trang, cùng ngày khác giờ, tuần qua năm, timezone/DST, không GPS, ẩn đầu/cuối, overlap, nền Gallery hủy/lỗi/EXIF, tổng và từng cụm đúng phiên.
5. Worker chạy cùng tracking, khóa màn hình, process death, hủy, codec không hỗ trợ, hết dung lượng, hàng đợi, mất quyền giữa lúc xuất và cold start. Đo RAM/CPU/pin, không suy ra đạt ngân sách từ kiểm tra tĩnh.
6. Widget trên launcher thật, ghim/resize, goal chưa có/đổi goal, 7 ngày/ngày mới/timezone, app bị đóng, phiên hiện tại và permissions bị từ chối. Kiểm tra không có GPS subscription/Start mới từ widget.
7. Paid/Family/backend chưa triển khai; xác minh entitlement server và đổi account thực tế ở mốc M5 sau, không tự mở Premium trong mã hiện tại.

Nguồn API đã đọc: [Media3 Transformer](https://developer.android.com/media/media3/transformer/getting-started), source tag 1.5.1 của [Transformer](https://github.com/androidx/media/blob/1.5.1/libraries/transformer/src/main/java/androidx/media3/transformer/Transformer.java), [BitmapOverlay](https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/BitmapOverlay.java), [Presentation](https://github.com/androidx/media/blob/1.5.1/libraries/effect/src/main/java/androidx/media3/effect/Presentation.java), [WorkManager foreground](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running), [widget](https://developer.android.com/develop/ui/views/appwidgets), [chia sẻ file an toàn](https://developer.android.com/training/secure-file-sharing/share-file).
