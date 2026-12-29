# Công việc còn lại — 29/12/2026

Theo yêu cầu mới nhất: tạm hoãn cấu hình Firebase, Meta và Play Console. Commit/push source hiện tại; không build APK, deploy backend hoặc bật thanh toán.

## 1. Xác minh bản source hiện tại

- Android/Rust mới được kiểm tra tĩnh, chưa biên dịch phần commerce và các sửa đổi sau APK 11:01. Chờ người dùng yêu cầu build chung.
- Chạy các test Android/Rust đã bổ sung khi đến đợt xác minh; 17 test chính sách backend đã pass trên Node 24, cần chạy lại CI với Node 22 theo runtime triển khai.
- Test trên điện thoại: xem ảnh không bị cắt đáy; chuyển ngôn ngữ không chớp; xem avatar; công tắc giọng nói; một nút Start; GPS ở màn chuẩn bị; attribution ⓘ và bản đồ theo theme.
- Test thực địa GPS khi đứng yên/chạy/đi bộ/đạp xe, tắt màn hình, khôi phục sau tiến trình bị dừng, mất tín hiệu rồi có lại. Chỉ user được Pause; GPS/mạng yếu không tự Pause.
- Test tải offline: tải dở, Wi-Fi/mạng yếu, thiếu bộ nhớ, khởi động lại, chế độ máy bay và cả hai theme.
- Test đầy đủ camera/video, Calendar, Story Editor, chia sẻ, recap và widget.

## 2. Kết nối dịch vụ thật — tạm hoãn

- Chốt application ID production và khóa ký/Play App Signing.
- Firebase: project, Google/Facebook Authentication, OAuth client, fingerprints, Firestore, App Check và quyền runtime.
- Meta: app, cấu hình Facebook Login, key hashes, redirect URI, yêu cầu review/live-mode.
- Play Console: tài khoản phát hành/thanh toán, thông tin thuế/ngân hàng, năm sản phẩm và base plans/giá/quốc gia.
- Backend: PLAY_PACKAGE_NAME, quyền Android Publisher, RTDN, cấu hình chi phí rồi deploy có chủ đích. Chưa có dịch vụ được triển khai.
- Hướng dẫn chi tiết: [COMMERCE_SETUP.md](COMMERCE_SETUP.md).

## 3. Hoàn thiện tài khoản và thương mại

- Trial 72 giờ có xác thực phía server, nhất quán khi đổi thiết bị/cài lại; hiện vẫn trial cục bộ.
- Liên kết Google/Facebook vào cùng tài khoản; đổi tài khoản và migration/cách ly DB, avatar, media, cache, exports. Hiện nhật ký cục bộ chỉ pin vào tài khoản đầu tiên, không hỗ trợ đổi chủ.
- Đồng bộ/khôi phục dữ liệu cloud nếu triển khai; đăng nhập hiện không tải lịch sử/ảnh/GPS lên cloud.
- Xóa tài khoản và dữ liệu, kể cả trường hợp chủ Family; xử lý vòng đời nhóm khi chủ nhóm cần rời/xóa nhóm.
- Nâng/hạ/đổi gói và offer nếu cần; hiện UI chặn mua thêm khi đã có quyền trả phí để tránh mua trùng.
- Hoàn thiện UX trạng thái gói/hết hạn và thông báo lỗi trước phát hành.
- Test Auth/Firestore emulator: phân quyền, race giành ghế Family, lời mời hết hạn/dùng lại và giao dịch trùng.
- Test Google Play sandbox: mua đủ năm gói, pending, restore, acknowledgement retry, renew, grace/on-hold, hết hạn, hoàn tiền/thu hồi, tài khoản sai và token thay thế.
- Test lease ngoại tuyến 24 giờ và thu hồi Family; hoàn thiện rate limits, giám sát lỗi/chi phí và vận hành backend.

## 4. Phát hành thương mại

- Chính sách riêng tư, điều khoản, URL hỗ trợ/xóa tài khoản và khai báo Data Safety/SDK.
- Hoàn tất review brand/assets/license, notices/SBOM và nghĩa vụ dependency theo plan.
- Kiểm thử pin, hiệu năng, bộ nhớ, GPS nền, quyền và không mất phiên/không lộ dữ liệu giữa tài khoản.
- Release signing, versioning, AAB, listing và internal/closed testing theo yêu cầu Play Console tại thời điểm nộp.
- Bản đồ gói tỉnh/thành tự phân phối/CDN/checksum chưa có; hiện offline là các vùng nhỏ qua MapLibre/OpenFreeMap. Xác minh giới hạn và quyền phân phối trước mở rộng.

Không coi phần commerce hiện tại là sẵn sàng thu phí thật: mới có source tích hợp, chưa build/test end-to-end hoặc triển khai dịch vụ.
