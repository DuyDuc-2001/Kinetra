# Hồ sơ, tiêu đề Home và icon môn — 29/12/2026

**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Trạng thái: sửa nguồn; **chưa compile/build/test**. APK hiện tại chưa chứa phần này hoặc các sửa sau build trước đó.

## Hồ sơ

- Đổi link “Đổi ảnh” thành “Chỉnh sửa hồ sơ” / “Edit profile”. Mở dialog trong màn hiện có, gồm ảnh đại diện, tên hiển thị và Lưu/Hủy.
- Chọn ảnh chỉ tạo preview; Hủy không ghi ảnh/tên mới. Lưu xử lý ảnh bằng pipeline EXIF/crop vuông/768 px hiện có ngoài UI thread và ghi avatar bằng thay file, sau đó lưu tên/revision vào settings cục bộ. Lỗi lưu được báo để thử lại; không có auth/backend mới.
- Tên trim/gộp khoảng trắng, tối đa 40 Unicode code point, chặn control character. Để trống dùng tên mặc định dịch theo ngôn ngữ. Home và Cá nhân dùng chung preference; listener cập nhật tên/avatar revision sau lưu, kể cả khi activity tạo lại trong lúc IO hoàn tất.
- Giới hạn hiển thị tên dài bằng ellipsis; không đổi owner ID, quyền trial hoặc dữ liệu buổi tập.

## Home

Chỉ bỏ chữ “Nhịp tập luyện” / “Workout rhythm”. Giữ hàng ngày, dấu hoàn thành, khoảng ngày và liên kết lịch sử; khoảng ngày căn phải.

## Ba icon đúng nguyên bản

- Nguồn người dùng xác nhận: `Runner, walker, and cyclist icons.png`, RGBA 2172×724. Giữ file gốc; copy nguyên byte sang `res/drawable-nodpi/sport_icons.png`.
- SHA-256 cả hai file: `c6d46d834905994053e868d059ed8bf458b6759de76b5a7105931b24f0f015e2`.
- Không vẽ lại/vector hóa, sửa contour, lọc, recolour hoặc xuất lại PNG. BitmapPainter chỉ chọn một trong ba panel 724×724 ở x=0/724/1448 khi vẽ; ảnh gốc không bị crop/ghi lại. Scale đồng tỷ lệ để hiển thị.
- Alias drawable `ic_sport_running/walking/cycling` được giải quyết qua Glyph → SportAssetIcon. Sport.icon dùng chung mapping nên Record/Live, tag Home, history, statistics, Calendar và marker GPS cùng dùng một nguồn. Biểu tượng empty state cũ cũng đổi. Không còn tham chiếu ba icon Lucide môn cũ trong nguồn Kotlin chính; giữ các file icon cũ để không sửa tài nguyên prototype ban đầu.
- Giữ navy/gradient gốc; dùng nền sáng nhỏ sau icon ở dark theme hoặc nơi icon trước đây màu trắng, tạo tương phản mà không đổi pixel icon. Tải/decode một bitmap dùng chung ngoài main thread, không decode mỗi lần vẽ.
- Widget hiện có nút môn bằng chữ, notification dùng logo Kinetra, Canvas Story/Recap dùng tên môn và tuyến; không có ba icon môn cũ ở các chỗ này để thay. Logo thương hiệu/nav chính không bị đổi thành icon môn.

## Kiểm tra

Kotlin PSI 57 file/0 parse error; XML, 427 mục EN/VI, tham chiếu/placeholder và diff check đạt. So sánh bytes/SHA-256 PNG; rà mọi tham chiếu icon môn cũ. Không compile, chạy test hoặc build APK. Cần thử sau build: Lưu/Hủy tên và ảnh, picker cancel/ảnh hỏng/IO lỗi/rotation, tên Unicode dài; ba icon sáng/tối/chọn môn/marker; ảnh chụp thật ở cỡ nhỏ.
