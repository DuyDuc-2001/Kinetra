# Hoàn thiện code cục bộ — 29/12/2026

Phạm vi: phần có thể làm trong workspace, không tạo/cấu hình tài khoản dịch vụ thật, không deploy, không build APK. Giữ toàn bộ đợt chuyển analytics về Rust chưa commit trước đó và tài nguyên HTML/plan gốc.

## Đã triển khai source

| Phần | Hành vi |
|---|---|
| Trial server | Không bắt đầu khi đăng nhập. Báo buổi tập đầu tiên bất đồng bộ sau khi core Start thành công. Mốc 72 giờ giữ theo hash danh tính Google/Facebook; liên kết provider dùng mốc sớm nhất, không cấp lại trial chỉ vì Firebase UID/cài đặt thay đổi. Báo offline có thể rút ngắn mốc đầu, không kéo dài quá server-now + 72 giờ. |
| Quyền core | Rust lưu trial đã xác minh riêng, ưu tiên nó thay trial mới trên thiết bị; không cho kéo dài/rollback. Quyền trả phí vẫn có lease ngoại tuyến tối đa 24 giờ. GPS không chờ RPC, không tự Pause vì lỗi xác thực/mạng. |
| Liên kết tài khoản | linkWithCredential giữ nguyên Firebase UID cho Google/Facebook. Credential thuộc tài khoản đã tồn tại khác bị từ chối; không tự gộp tài khoản/giao dịch. Có reauthentication trước xóa. |
| Đổi tài khoản | Namespace riêng cho DB, files, cache, no-backup, external app directories, preferences và WorkManager. Giữ identity SDK/installation/routing ở vùng chung cần thiết. Chặn khi còn buổi tập hoặc đang lấy quyền sở hữu GPS. |
| Chuyển nhật ký | Khi đăng nhập tài khoản mới, user chọn nhật ký riêng hoặc chuyển toàn bộ nhật ký khách vào tài khoản. Mapping đổi bằng commit; không copy/dời DB đang mở. Guest có namespace mới sau khi chuyển. Tài khoản cũ mở lại namespace cũ. Không gộp hai tài khoản đã tồn tại, không đồng bộ cloud. |
| Ranh giới tiến trình | Chuyển account bằng Activity nội bộ NoDisplay ở tiến trình riêng, kết thúc tiến trình cũ trước mở lại Main. Không đổi đường dẫn dưới worker/native handle còn chạy. WorkManager chỉ khởi tạo ở tiến trình chính. |
| Dọn khi đổi | Hủy work/export, thu hồi URI bản sao, xóa tệp chia sẻ tạm, dọn notification và làm trống widget trước khi chuyển. Các bản sao bên nhận đã lưu không thể thu hồi. |
| Family | Mời/tham gia/rời/xóa thành viên, giới hạn 4 với transaction; kiểm tra lại ledger chủ nhóm khi cấp lời mời/join. Owner có thể giải thể nhóm mà không tự hủy thuê bao. Không có API xem nhật ký người khác. |
| Xóa tài khoản | Cần recent-auth <=5 phút và xác nhận. Khóa truy cập thường, kiểm tra/cancel auto-renew ở Play, giải thể/rời Family, xóa lời mời, bỏ token/UID khỏi receipt, xóa Firebase user và account. Lỗi có scheduled retry. Fences ngăn request cũ tạo lại account/receipt trong lúc xóa. |
| Xóa cục bộ | Sau server-confirm, ghi marker và dọn namespace ở lần mở lại sau khi tiến trình cũ kết thúc. Không xóa thư mục accounts chứa các namespace khác. Nếu dọn thất bại thì giữ marker để thử lại. |
| Retention | Hash provider/trial, hash receipt và hash UID fence sau xóa có retainUntil 90 ngày; scheduled cleanup xóa sau hạn. Không giữ raw token/UID trong receipt tombstone. Cần chủ app duyệt retention và hành vi Lifetime trước bán. |
| Đổi gói | SDK replacement với oldPurchaseToken; cá nhân → Family áp dụng CHARGE_FULL_PRICE, các đổi thuê bao còn lại DEFERRED. Server giữ quyền cũ khi pending replacement và theo item mới sau renewal. Lifetime không consume; sau xác minh thì dừng auto-renew thuê bao cũ. |
| Thanh toán/lỗi | Giá từ Play; hiển thị pending, grace, canceled, on-hold, paused, expired và lịch thay đổi. Không mở quyền từ pending/callback đơn thuần; chặn mua thêm khi có payment pending. Khôi phục khi quay lại từ ví ngoài, lỗi mạng/store và retry. |
| Vận hành server | Per-UID 60 RPC/phút, App Check, kiểm tra provider/revoked identity, verify/ack idempotent, RTDN requery, reconciliation và deletion cleanup. |

## Kiểm thử đã chạy

- **55 test Rust host pass**: engine/GPS/manual pause/recovery, journal/membership/trial, analytics/calendar và sharing. Thêm 2 test authoritative trial, gồm tài khoản đã hết trial trên một cài đặt mới và chống kéo dài mốc.
- **36 test backend pass với dependency double**, 1 test rules dành cho emulator được skip trong chế độ này.
- **37/37 test pass với Firestore emulator thật**: dùng cùng service.js, transaction SDK thật, hai người tranh ghế Family cuối, giao dịch trùng/khác chủ, ack retry, trial/linking, deletion retry/fence/cleanup, rate limit; REST trực tiếp bị rules từ chối read/write. Play và Auth Admin dùng mock, không phải giao dịch thật hoặc đăng nhập thật.
- Emulator dùng bản 1.19.8 phù hợp JDK 17 có sẵn, tải từ Google, đối chiếu size/checksum từ firebase-tools 13.35.1. Cần chạy lại CI/deployment trên runtime hỗ trợ hiện hành; đây không phải kiểm chứng production hay emulator mới nhất.
- Đã đọc bytecode FileSource của MapLibre 13.8.1: SDK lấy cache qua getFilesDir/getExternalFilesDir/getCacheDir và preferences, phù hợp các Context override; chưa thay thế test native thật.
- Kotlin parse, resource XML, EN/VI keys/placeholders/reference, rustfmt và JS syntax/module discovery. Đã viết 5 test Robolectric cho routing/adoption/SQLite/config-context, chưa chạy vì chưa đến đợt build Android.

## Rà các luồng app

- UI: giữ theme/VI-EN; trạng thái chuyển account che nội dung cũ, không thêm tab/screen đăng nhập thứ hai. Tên gói/trạng thái được dịch thay vì in SKU/API enum thô.
- GPS: transition guard ngăn Start mới giữa lúc đổi account; đổi account không được dùng để cắt buổi đang ghi. Các test drift, mất GPS, manual pause và recovery hiện có vẫn pass.
- Offline: MapLibre nhận application Context cùng namespace; metadata/consent/visit ledger và WorkManager đi theo account. Chưa kiểm thử native storage/worker restart trên điện thoại.
- Camera/Calendar: repository/core/media paths giữ cùng namespace trong cả tiến trình; gate kiểm tra qua core. Calendar mới vẫn dùng dữ liệu Rust.
- Share/Recap: hủy work và URI khi chuyển account; không nuốt CancellationException trong tải media/period để tránh công bố kết quả lỗi của request đã bị hủy.
- Widget: làm trống ngay lúc chuyển, tải lại từ account mới sau init; không để thống kê user trước tiếp tục hiển thị như của user sau.

## Chưa thể xác nhận trong lượt này

Không compile Android, không chạy Robolectric/Compose/thiết bị hoặc APK. Namespace/NoDisplay/native restart, CameraX/video codecs, MapLibre offline/cache, FileProvider, Billing SDK và actual Google/Facebook sign-in cần integration/device validation. Play sandbox, Firebase project/App Check/Meta review và deploy vẫn cần cấu hình chủ app đã yêu cầu để sau.

Không tuyên bố đồng bộ cloud, gộp hai tài khoản đã tồn tại, khôi phục Lifetime sau xóa account, luật/chính sách pháp lý hoàn chỉnh hoặc đủ điều kiện phát hành. Backend API/retention và bản nháp pháp lý cần đối chiếu với dịch vụ được triển khai thực tế.

## Tài liệu và dependency

- `COMMERCE_SETUP.md`: cấu hình dịch vụ khi chủ app sẵn sàng.
- `DEPENDENCY_INVENTORY.json`: 110 package Rust, 38 declared Android coordinates, 292 package backend. Sinh offline bằng `python3 scripts/dependency-inventory.py`; chưa phải SBOM Android transitive/native đã resolve.
- `legal/PRIVACY_POLICY_DRAFT_VI.md`, `legal/PRIVACY_POLICY_DRAFT_EN.md`, `legal/TERMS_DRAFT_VI.md`: bản nháp có placeholder chủ thể/liên hệ/market; chưa public.
- Nguồn chính sách tham khảo: https://support.google.com/googleplay/android-developer/answer/13327111 và https://support.google.com/googleplay/android-developer/answer/10144311 . Cần URL xóa tài khoản bên ngoài app và chính sách public hoạt động trước release; chưa tạo/publish thay chủ app.
