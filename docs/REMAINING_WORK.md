# Công việc còn lại — cập nhật 29/12/2026

Các phần source cục bộ trong danh sách user đã được triển khai và ghi tại [COMMERCE_REVIEW.md](COMMERCE_REVIEW.md). Chưa build APK/deploy. Các đợt Rust analytics trước đó được giữ nguyên.

## Cần xác minh khi user yêu cầu build

- Compile Android/sinh binding/native ABI, chạy Kotlin/Robolectric/Compose tests (gồm 5 routing test mới), test process restart, migration guest/legacy và cách ly namespace với MapLibre/WorkManager/FileProvider thực.
- Test Google/Facebook sign-in/link/re-auth/cancel, đổi account khi app đang nền/đổi cấu hình, xóa account khi mất kết nối/response bị mất.
- Play license-test: mua đủ năm gói, pending/restore, ack retry, upgrade/downgrade/deferred renewal, Lifetime stopping renewals, grace/on-hold/refund/revoke.
- Thiết bị: các sửa UI, GPS thực địa/tắt màn hình/process death, pin/PSS; tải offline và phục hồi; camera/video/Calendar/Story/Share/Recap/widget.

## Cấu hình thật — vẫn để sau theo yêu cầu

- Chốt application ID và signing; Firebase project/provider/App Check/Functions/Firestore; Meta app/review; Play merchant/products/prices/regions/testers.
- Quyền Android Publisher, PLAY_PACKAGE_NAME, RTDN, budget/monitoring rồi deploy được chủ app cho phép.
- Backend hiện đã test Firestore emulator; Auth/Play trong test dùng mock. Chạy CI Node 22 và emulator/runtime hiện hành trước triển khai.

## Chốt sản phẩm và pháp lý trước phát hành

- Chủ thể/liên hệ/market/age trong bản nháp privacy VI/EN và terms; URL policy/hỗ trợ/yêu cầu xóa ngoài app; Data Safety và SDK disclosures.
- Duyệt retention 90 ngày và hành vi xóa account mất liên kết khôi phục Lifetime, định nghĩa Lifetime/chính sách ngừng dịch vụ.
- Resolve Android transitive/native SBOM, hoàn tất license/asset/notice review. Source inventory đã sinh, chưa phải release clearance.
- Release signing/version/AAB/listing/internal-closed testing và nghiệm thu hiệu năng/độ chính xác.

## Phạm vi chưa bổ sung

- Đồng bộ/khôi phục nhật ký cloud, gộp hai tài khoản đã tồn tại và chuyển dữ liệu giữa điện thoại không nằm trong phần commerce cục bộ này. Hiện hỗ trợ chuyển toàn bộ guest diary sang một account mới, giữ account cũ riêng.
- History/editor/sharing còn một số lọc ngày ở Kotlin, visit ledger/offline policy còn migration riêng; không cần chuyển các API phần cứng Android sang Rust.
- Bản đồ gói tỉnh/thành tự phân phối/CDN/checksum chưa có; hiện offline là vùng nhỏ MapLibre/OpenFreeMap.
- Chưa có benchmark Android trước/sau để định lượng tăng tốc/pin.
