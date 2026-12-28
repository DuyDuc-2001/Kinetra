# Các sửa đổi trong đợt review

## Audio Coach mỗi kilomet (chưa build/test)

- Bỏ giáo án tập luyện, mục tiêu theo buổi, bài tập ngắt quãng và phân tích nâng cao khỏi phạm vi V1. Giữ thống kê cơ bản, kỷ lục cá nhân và mục tiêu tuần hiện có.
- Audio Coach áp dụng cho chạy bộ, đi bộ và đạp xe. Khi buổi tập đang Recording vượt mốc 1 km, 2 km, 3 km…, foreground tracking service xếp hàng đọc từng mốc nên vẫn hoạt động khi tắt màn hình.
- Chạy bộ/đi bộ đọc môn, tổng kilomet và pace tức thời lấy từ tốc độ GPS hiện tại. Đạp xe đọc môn, tổng kilomet và tốc độ hiện tại theo km/h. Nếu GPS chưa cho tốc độ hợp lệ, giọng đọc nói rõ chỉ số hiện tại chưa xác định thay vì dùng pace trung bình.
- Khi service được khôi phục hoặc người dùng bật tính năng giữa buổi, các mốc cũ không bị phát lại. Khi một cạnh nối sau mất GPS vượt nhiều mốc, từng mốc mới được đưa vào hàng đợi theo thứ tự.
- Màn Record và Cá nhân cùng mở cài đặt bật/tắt, hiển thị trạng thái và có nút thử giọng tiếng Việt. Audio Coach vẫn theo gate dùng thử/Premium hiện có; Free sau trial không phát giọng.
- Chỉ kiểm tra tĩnh theo `AGENTS.md`; chưa compile, chạy unit test, thử TextToSpeech tiếng Việt khi màn hình tắt hoặc build APK.

## Bản đồ ngoại tuyến và ảnh đại diện (chưa build/test)

- Mục Cá nhân → Bản đồ ngoại tuyến và nút bản đồ ở màn Record nay mở trình quản lý vùng thật. Người dùng kéo bản đồ chọn tâm, đặt tên, chọn bán kính 2–12 km rồi tải dữ liệu zoom 8–16 cho cả giao diện sáng và tối.
- Vùng MapLibre được lưu trong cơ sở dữ liệu/cache riêng của ứng dụng và tự được renderer dùng lại khi mất mạng. Danh sách vùng hiển thị tiến độ, dung lượng tài nguyên đã xử lý; hỗ trợ tạm dừng, tiếp tục và xác nhận xóa. Tải tiếp tục trong tiến trình ứng dụng khi rời màn quản lý.
- Theo Terms OpenFreeMap cập nhật 19/12/2026, mỗi lượt offline phải tối đa 3.000 tile và 50 MB, dùng downloader MapLibre mặc định và User-Agent định danh ứng dụng. Code đặt tile limit 3.000, tự dừng region ở ngưỡng an toàn 48 MB; MapLibre 13.8.1 mặc định tạo User-Agent gồm package/version Kinetra. Nguồn: https://openfreemap.org/tos/ và https://openfreemap.org/quick_start/ .
- Tâm mặc định lấy điểm cuối của buổi tập gần nhất nếu có; nếu chưa có tuyến, bản đồ mở ở toàn cảnh Việt Nam để người dùng tự kéo chọn. Không tạo nguồn vị trí/GPS thứ hai và không đưa tọa độ vùng vào core hoặc dịch vụ tracking.
- Mục Đổi ảnh dùng picker hệ thống nên không cần quyền đọc toàn bộ thư viện. Ảnh được đọc theo EXIF, xoay đúng hướng, crop vuông giữa, giảm tối đa 768×768 JPEG rồi lưu app-private bằng thay tệp nguyên tử. Trang chủ và Cá nhân đọc cùng tệp; ảnh mất khi gỡ ứng dụng như dữ liệu cục bộ hiện tại.
- Đã đối chiếu trực tiếp chữ ký `OfflineManager`, `OfflineRegion`, status/observer và `OfflineTilePyramidRegionDefinition` trong AAR MapLibre 13.8.1 cục bộ; `git diff --check` đạt. Chưa compile, chạy test, tải tile thật, thử tắt mạng hoặc đo dung lượng theo quy tắc `AGENTS.md`.

## Camera review và media viewer (chưa build/test)

- Màn camera trước khi chụp/quay đã thay layout chức năng tạm bằng bố cục bám `camera-ui.html`: nền đen, nút quay lại tròn, preview 358:448 bo 44dp, flash nổi, tab Ảnh/Video, shutter tròn và nút đổi camera. Bỏ chữ “GPS vẫn ghi”, slider zoom và dãy nút chữ khỏi màn chính.
- Video dùng trạng thái/nút đỏ theo mẫu, hiển thị bộ đếm và vòng tiến độ, tự dừng ở 15 giây rồi chuyển sang bước duyệt; microphone được dùng khi đã cấp quyền hoặc được hỏi khi chọn Video.
- Ảnh và video mới chụp không còn được hoàn tất ngay trong callback CameraX. Camera mở bước duyệt theo `camera-ui.html`, xem trước tệp thật và chỉ gọi hoàn tất media khi người dùng bấm dấu kiểm.
- Dấu X, mũi tên quay lại và nút Back ở bước duyệt đều hủy reservation và xóa tệp app-private; video có player xem lại trước khi xác nhận.
- Album và viewer media chừa toàn bộ safe drawing inset của thiết bị, giữ hàng thông tin/điều hướng/“Chèn kết quả” phía trên thanh điều hướng thay vì bị cắt.
- Viewer/album ràng buộc nội dung theo đúng chiều cao sheet trước khi cấp `weight` cho ảnh và áp navigation inset trực tiếp vào Column; ảnh không còn đẩy metadata/hàng nút vượt khỏi đáy rồi bị Surface clip.
- Bỏ `FLAG_SECURE` khỏi camera, lịch/chi tiết buổi tập và đặt dialog album/viewer thành `SecureOff`, nên các màn này cho phép chụp/ghi màn hình theo cài đặt hệ thống.
- Thay đổi này mới được kiểm tra tĩnh (`git diff --check`), chưa compile, chạy test hoặc build APK theo `AGENTS.md`.

## Nối lại GPS và zoom ảnh tuyến (chưa build/test)

- Khi đang Recording và GPS mất/cho fix yếu, core giữ điểm tốt cuối. Fix tốt đầu tiên khi tín hiệu trở lại được nối bằng cạnh thẳng nếu tốc độ suy ra không vượt trần của môn; Pause/Resume, recovery, đổi thiết bị GPS và cạnh nhảy quá tốc độ vẫn ngắt segment.
- Cạnh hợp lệ được cộng vào distance, moving time, vận tốc/pace trung bình, kcal và split. Một cạnh dài có thể hoàn tất nhiều split; không dùng tốc độ tức thời của fix mới để đại diện cho toàn khoảng mất tín hiệu.
- Ảnh tuyến đã lưu hỗ trợ pinch 1×–4×, kéo khi đang phóng to và nút về toàn tuyến. Một ngón ở mức 1× vẫn dành cho cuộn màn hình; marker ảnh phóng/kéo cùng tuyến.
- Ba ca Rust mới/được sửa bao phủ nối qua fix yếu, trạng thái đứng yên trước khi mất GPS, distance/moving time/segment và nhiều split. Chưa chạy vì môi trường hiện không có `cargo`; chưa compile hoặc build Gradle theo `AGENTS.md`.

## Thanh điều hướng chỉ còn icon (chưa build/test)

- Bỏ nhãn hiển thị dưới cả năm mục Trang chủ, Lịch, Ghi, Thống kê và Cá nhân; giữ nguyên vùng bấm, màu trạng thái chọn và nút Ghi nổi.
- Tên từng mục vẫn được gắn vào icon làm mô tả trợ năng. Thay đổi chỉ được kiểm tra tĩnh, chưa compile hoặc build APK theo `AGENTS.md`.

**Cập nhật build:** APK debug M3/M5 đã build thành công, signature/zipalign đạt; không chạy test/lint hoặc cài app. Sau đó đã sửa popup quyền lần mở đầu, **phần quyền chưa compile/build lại**. Xem [BUILD_REPORT.md](BUILD_REPORT.md). Các ghi chú “chưa build” của M3/M5 bên dưới mô tả thời điểm triển khai trước lần build này; nghiệm thu chức năng và test vẫn chưa làm.

## Popup quyền lần mở đầu (sau APK M3/M5, chưa build lại)

- Không thêm screen onboarding. MainActivity đợi repository ready và Activity RESUMED rồi gọi popup hệ thống cho các quyền runtime còn thiếu: vị trí chính xác/gần đúng cùng lần, camera, microphone, thông báo từ Android 13; bỏ camera/microphone khi thiết bị không hỗ trợ.
- Đánh dấu một lượt yêu cầu trước khi launch để không lặp khi xoay màn hình, resume hoặc bị từ chối; không tự ghi buổi, bật camera/microphone hoặc bắt đầu trial. Request lỗi trước khi launch sẽ bỏ cờ để thử lại ở lần resume sau.
- Hiện app chưa có login. Khi thêm auth, mốc tự hỏi quyền phải nằm sau đăng nhập thành công, không chỉ sau repository ready.
- Giữ kiểm tra quyền tại tính năng cho quyền một lần/bị thu hồi. Start chỉ hỏi lại vị trí khi thiếu; không hỏi lặp thông báo mỗi lần Start. Nếu người dùng bấm Start trong lúc popup đầu đang chạy, chờ callback thay vì mở hai request chồng nhau.
- Không thêm quyền đọc/ghi toàn bộ bộ nhớ, READ_MEDIA_* hoặc ACCESS_BACKGROUND_LOCATION: dữ liệu ở app-private; Gallery/SAF dùng quyền trên mục người dùng chọn. INTERNET/foreground service là quyền manifest, không có dialog runtime riêng.
- Đã viết 3 ca kiểm tra chính sách quyền (SDK 32/33, nâng từ gần đúng, thiết bị thiếu camera/mic và đã cấp đủ). Chưa chạy test hoặc compile/build sau sửa này. APK Kinetra-debug-20261228-M3-M5.apk vừa build trước đó chưa chứa luồng mới.
- Nguồn đối chiếu: https://developer.android.com/training/permissions/requesting ; https://developer.android.com/training/data-storage/app-specific ; https://developer.android.com/develop/sensors-and-location/location/permissions .

## M5b/M5c Story, chia sẻ, widget và recap (mã mới, chưa build)

- Story ảnh/video thật, kéo X/Y và pinch quanh tâm cử chỉ, scale 40–180%, lưu theo media/tỷ lệ. Dùng cùng Canvas/model cho preview/PNG/video overlay; chỉ km/pace/thời gian di chuyển/GPS/logo, có ẩn đầu/cuối và xuất tuyến PNG trong suốt.
- Chia sẻ nhiều media ngày/tháng theo thứ tự chọn, bản sao bỏ vị trí, ACTION_SEND/SEND_MULTIPLE + FileProvider/ClipData/quyền đọc tạm. Worker nền có tiến độ, hủy, kiểm tra quyền và giới hạn một lượt render nặng; giữ bản gốc. Có lưu bản sao qua thư mục người dùng chọn.
- Widget 7 ngày lấy mục tiêu thật, mở Record theo môn hoặc phiên hiện tại, không gọi GPS/Start. Recap tuần/tháng theo timezone phiên, chọn từng buổi, nền Calendar/Gallery, kéo cụm/scale, phân trang 12 cụm, cảnh báo chồng lấn, xuất một/tất cả trang PNG 1440×1800.
- Schema v5; chrono/chrono-tz để phân ngày, Cargo.lock cập nhật không build và giữ phiên bản thiserror cũ. Tách kết nối đọc chia sẻ khỏi hàng đợi GPS. Media3 Transformer/Effect 1.5.1 và WorkManager 2.10.0 mới khai báo, chưa resolve/compile.
- Kiểm tra tĩnh: PSI 35 file Kotlin không lỗi cú pháp (không phân giải kiểu), XML, tham chiếu drawable, FileProvider chỉ outgoing, SQL migration v4/v5 trong SQLite tạm, Cargo metadata --locked --no-deps --offline, rustfmt/diff. Thêm 8 test Rust + 8 JVM chưa chạy. Chi tiết: [SHARING_WIDGET_RECAP.md](SHARING_WIDGET_RECAP.md).

## M3 Camera và Calendar ảnh (mã mới, chưa build)

- Đã nối CameraX/Media3 với core schema v4, media theo phiên, chụp/quay trong buổi, thumbnail riêng, Calendar ảnh, album, cover, ghi chú và marker trên ảnh tuyến tĩnh. Bám các hàm calendar()/gallery()/photo() và CSS gốc; không mang ảnh/video mô phỏng vào app.
- Trial cục bộ 72 giờ từ buổi đầu, chặn cả thao tác FFI và đọc thumbnail/original, giữ quyền chụp đến hết buổi đã được cấp quyền. Chưa có xác thực backend hoặc trả phí; không tự mở Premium.
- Đã kiểm tra cú pháp Kotlin (PSI, 23 file, không phân giải kiểu/không compile app), Rust parser/rustfmt, manifest XML, drawable references, diff và SQL migration trong SQLite tạm. Đã viết 8 test Rust + 4 test JVM cho M3, **chưa chạy**. Chưa resolve các dependency CameraX/Media3 mới, sinh UniFFI hoặc build APK. Các số test pass của APK cũ không áp dụng mã mới.
- Chi tiết luồng, đối chiếu HTML, giới hạn và kịch bản nghiệm thu: [M3_CAMERA_CALENDAR.md](M3_CAMERA_CALENDAR.md).

## Yêu cầu mới: chỉ người dùng dừng buổi tập (chưa build)

- Bỏ toàn bộ chuyển trạng thái AutoPaused do tốc độ/đứng yên; giữ enum cho dữ liệu cũ, chuẩn hóa trạng thái tự dừng cũ về Recording khi tick. Bộ lọc trôi GPS vẫn hoạt động độc lập.
- GPS yếu/mất chỉ cảnh báo; đồng hồ Recording tiếp tục. Fix accuracy >10 m không cộng quãng đường hoặc thêm tuyến; fix tốt trở lại thiết lập đoạn mới, không nối qua khoảng mất tín hiệu.
- Live giải thích đồng hồ vẫn chạy khi GPS chưa tốt. Mạng chỉ ảnh hưởng bản đồ online; bản đồ lỗi tự thử lại mỗi 15 giây khi màn hình đang hoạt động, ngoài nút Thử lại.
- Pause thủ công không bị GPS/mạng tự hủy. Cơ chế khôi phục sau khi tiến trình bị đóng vẫn giữ bước xác nhận riêng như trước.
- Cập nhật/bổ sung ca hồi quy đứng yên, GPS yếu/mất rồi phục hồi. Chỉ kiểm tra định dạng Rust; chưa chạy test, chưa biên dịch, chưa build APK cho thay đổi này. Báo cáo build cũ không áp dụng cho mã mới.

## Ghi nguồn bản đồ gọn hơn (chưa build)

- Dòng ghi nguồn rút gọn `© OpenStreetMap · © OpenMapTiles` hiển thị 5 giây sau khi bản đồ sẵn sàng rồi thu lại. Giữ nút thông tin attribution có sẵn của MapLibre để mở chi tiết nguồn/giấy phép.
- Không đè dòng copyright dài thường trực lên bản đồ; lỗi tải chỉ hiện cảnh báo liên quan.
- Đối chiếu quy tắc thu gọn sau 5 giây: https://osmfoundation.org/wiki/Licence/Attribution_Guidelines#Interactive_maps . Chưa biên dịch hoặc kiểm tra trực tiếp nút/dialog trên thiết bị cho thay đổi này.

## Ảnh tuyến cho hoạt động đã lưu (chưa build)

- Chỉ LiveScreen tạo MapView tương tác. Record trước Start dùng khung chờ; Trang chủ/chi tiết hoạt động đã lưu dùng SavedRoutePreview, không khởi tạo MapView hoặc tải tile.
- Khi Finish đã lưu thành công, đọc toàn bộ route cuối từ SQLite rồi tạo một ảnh 768×432 bằng MapSnapshotter với bounds bao trọn tuyến, padding và mức zoom giới hạn cho tuyến rất ngắn. Tạo ảnh riêng một lần trong bước hoàn tất, không chụp theo camera người dùng đang kéo, không dùng danh sách điểm UI có thể chưa cập nhật đủ.
- Lưu JPEG chất lượng 85 trong filesDir/route-previews; đọc/ghi ngoài luồng UI, cache bitmap trong RAM tối đa 4 MiB. Ảnh giữ attribution của SDK. Dùng ContentScale.Fit để không cắt mất đoạn tuyến khi đặt vào card khác tỷ lệ.
- Tạo ảnh không chặn lưu buổi tập; giới hạn chờ render 12 giây. Nếu mất mạng, lỗi renderer, buổi cũ chưa có ảnh hoặc tiến trình kết thúc trước khi ảnh hoàn tất, hiển thị tuyến GPS cục bộ; không tự tải bản đồ khi xem lịch sử. Chưa có tạo lại ảnh cho các buổi cũ.
- Đối chiếu chữ ký API MapSnapshotter/Options/Style.Builder từ AAR MapLibre 13.8.1 đang cài và kiểm tra git diff --check. Chưa biên dịch, chạy test, thử trên máy hoặc đo CPU/RAM/pin. Kỳ vọng giảm số renderer, request mạng và chi phí cuộn; thêm dung lượng lưu ảnh và một lượt render có giới hạn khi hoàn tất buổi tập.

## Bản đồ nền

- Thêm MapLibre Native Android 13.8.1 và quyền Internet/network state.
- Dùng OpenFreeMap Positron/Dark cho bản đồ đường phố sáng/tối; đã kiểm tra hai URL style trả JSON hợp lệ. Không dùng API key, không tải hàng loạt tile công cộng OSM.
- Trước tối ưu ảnh tĩnh, Home, Record, Live và kết quả cùng dùng component `StreetMap.kt`; hiện chỉ Live dùng bản đồ tương tác như ghi chú mới ở trên. tuyến vẽ bằng GeoJSON trên tọa độ địa lý, mỗi đoạn GPS riêng một LineString. Có marker đầu/cuối, kéo/phóng to và nút về tuyến. Camera giới hạn zoom để không phóng đại vài mét thành nét chiếm toàn màn hình.
- Khi khởi tạo/tải bản đồ lỗi, giữ chế độ vẽ tuyến GPS và nút thử lại; không thay đổi tracking service hoặc chờ mạng để bắt đầu tập.
- MapView theo lifecycle của màn hình, dừng renderer khi app ra nền; không bật nguồn GPS thứ hai. Panel Live đo chiều cao để không che credit bản đồ.
- Credit/liên kết OSM và OpenMapTiles hiện ngắn rồi thu gọn theo cập nhật ở trên; giữ dialog attribution của SDK. Screenshot fixture chủ động tắt native renderer, nên ảnh fixture không dùng để xác minh bản đồ đường phố.
- Đã có mã tải/xóa/tạm dừng vùng offline và báo dung lượng tài nguyên theo vùng như phần cập nhật đầu tài liệu. Chưa có popup gợi ý ở lần tập thứ hai, giới hạn tổng dung lượng toàn ứng dụng hoặc nghiệm thu GPU/16 KiB của SDK mới.

Nguồn đã đối chiếu: [MapLibre Android](https://maplibre.org/maplibre-native/android/examples/getting-started/), [OpenFreeMap quick start](https://openfreemap.org/quick_start/), [OpenFreeMap attribution/usage](https://openfreemap.org/). Provider nhận các yêu cầu tile theo vùng đang xem; app không gửi lịch sử hoặc toàn bộ tuyến GPS cho provider. Nguồn bản đồ công cộng không có SLA.

## Pause và thời gian

- Nguyên nhân trước sửa: Live/notification dùng `elapsedMs`, tức tổng thời gian kể từ Start, gồm cả Pause. Máy trạng thái đã ngừng cộng khoảng cách/moving time nhưng đồng hồ vẫn tăng.
- Thêm `activeMs` riêng cho thời gian tập: tăng ở Recording, dừng ở ManualPaused/AutoPaused. Live và notification dùng cùng counter này. Pause thủ công vẫn cần bấm Tiếp tục; GPS tốt trở lại hoặc di chuyển không tự hủy Pause.
- Tổng thời gian vẫn giữ riêng; tổng kết phân biệt Thời gian tập, Tổng thời gian, Di chuyển và Tạm dừng. Pace/calories không tăng vì thời gian Pause.
- Quy tắc AutoPause trước đây đã được thay thế bởi yêu cầu chỉ người dùng dừng, ghi ở đầu tài liệu.
- Schema v3 giữ database/checkpoint cũ. Các phiên cũ không biết thời gian Pause chính xác giữ `activeMs = null`, hiển thị “—”; không tự tạo số liệu quá khứ. Lần build sau phải sinh lại UniFFI Kotlin để nhận field mới.

## Tuyến khi ngồi yên

- Nguyên nhân trước sửa: mẫu GPS hợp lệ nhưng tốc độ bằng 0 vẫn được thêm vào polyline; Canvas fit toàn bộ extent nhỏ nên jitter vài mét trông như một tuyến lớn, dù km và calories bằng 0.
- Với mẫu đứng yên, giữ marker đầu tiên nhưng không thêm từng điểm trôi vào tuyến. Khi chuyển động lại sau đoạn đứng yên, bắt đầu segment mới để không nối qua phần drift bị bỏ.
- UI xử lý tương thích các phiên cũ có cả distance/moving time bằng 0: chỉ hiển thị marker vị trí, giữ nguyên dữ liệu gốc trong SQLite.
- Quality “GPS tốt” hiện chỉ dùng cho accuracy ≤10 m; 10–35 m là yếu. Chỉ số này mô tả vị trí ước tính, không xác nhận người dùng đang chuyển động. Đây là ngưỡng ban đầu, cần hiệu chỉnh bằng trace thực địa.

## Kiểm tra đã làm và còn chờ

Đã đọc API/source đúng tag MapLibre, kiểm tra style JSON, XML và rustfmt. Sau yêu cầu build, 4 test geometry bản đồ, toàn bộ 19 test Rust (gồm 5 ca hồi quy mới) và 2 test Kotlin–Rust đã chạy đạt. UniFFI đã được sinh lại và Android biên dịch thành công.

Còn chờ kiểm tra thực tế: style sáng/tối khi có/mất mạng, Pause đứng đồng hồ trên UI/notification, ngồi yên 1–2 phút không sinh polyline, đủ ba môn ngoài trời; hoàn thiện notice/dependency SDK mới và kiểm thử tiếp cận MapView.

## Commit và CI

Repo đích do người dùng chỉ định: `DuyDuc-2001/Kinetra`, nhánh `main`. Dùng checkout riêng trong `.tools/publish` vì `.git` ở workspace là mount chỉ đọc. Không đưa `.tools`, SDK/JDK/NDK, cache, database, token, keystore, APK hoặc mã UniFFI sinh tự động lên repo.

Workflow chuyển sang `workflow_dispatch` để push mã trong đợt sửa **không tự chạy build APK trên GitHub**. Chỉ chạy khi người dùng yêu cầu build chung.
