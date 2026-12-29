# Nút giữa điều hướng / Start và ripple — sau APK 29/12/2026

**Đã được thay thế bởi plan người dùng duyệt sau đó:** nav giữa dùng activity/chỉ điều hướng, không còn Start tại setup. Xem [START_AND_AUDIO_CONTROLS.md](START_AND_AUDIO_CONTROLS.md). Nội dung bên dưới là hành vi cũ của đợt sửa trước.

**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Trạng thái: sửa nguồn, **chưa compile/build/test**. APK hiện tại chưa có các sửa sau build: footer media, map presentation và nút giữa này.

## Hành vi

- Từ Home/Calendar/Statistics/Profile, lịch sử, chi tiết buổi hoặc quản lý bản đồ: nút giữa mở màn chuẩn bị, không tự Start. Kiểm tra màn thật đang hiện, không chỉ `tab == 2` vì offline/detail có thể đang phủ tab này.
- Đã ở đúng Record/setup và chưa có phiên: bấm nút giữa dùng chung `requestWorkoutStart` với nút Start lớn. Giữ môn đã chọn, kiểm tra quyền qua MainActivity và đếm ngược 3 giây trước khi gửi Start.
- Đang đếm ngược: nút giữa disabled, nhãn TalkBack báo countdown; không reset/nhân đôi đếm ngược. Nút Hủy hiện có vẫn hoạt động. Điều hướng/rời app/đổi môn/hủy làm vô hiệu callback quyền cũ; mở Record bằng widget vẫn chỉ điều hướng, không Start.
- Có phiên đang ghi hoặc tạm dừng: chỉ mở lại phiên đó; không Start phiên mới, không tự Resume/Pause.
- MainActivity không ghi đè callback hoặc mở request quyền thứ hai khi đã có request Start chờ. Lỗi launch quyền giải phóng callback chờ để thử lại.

## Hình và hiệu ứng

Bỏ selectable khỏi ô chữ nhật của tab giữa. Đặt clickable/Role.Button ngay trên vòng tròn xanh (clip CircleShape trước indication), giữ kích thước, viền, bóng và offset nổi của HTML. Ripple theo hình tròn; khoảng trống quanh nút không còn vùng nhấn vuông. Giữ icon play cho setup/Start và activity cho phiên hiện tại. Nhãn truy cập đổi theo tác vụ thực, có EN/VI.

## Kiểm tra

- Kotlin PSI 52 file / 0 lỗi parse, không phân giải kiểu/compile; XML, resource EN/VI (414 mục), tham chiếu/placeholder và diff check đạt.
- Viết 4 ca policy cho điều hướng, Start khi ready, nhấn lặp/countdown và phiên đã tồn tại; 2 ca UI cho callback/hit target tròn và disabled. **Chưa chạy**, không phải bằng chứng đã thấy ripple thật trên máy.
- Cần thử sau build: nhấn/giữ nút ở mép tròn, dark/light, từ từng tab và offline/history; chọn cả ba môn; deny/grant vị trí; nhấn lặp cả hai nút; Back/Home khi đếm ngược; khôi phục phiên Pause không bị resume ngoài ý muốn.
