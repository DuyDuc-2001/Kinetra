# Một nút Start và công tắc giọng nói trực tiếp — sau APK 11:01 ngày 29/12/2026

Người dùng đã chấp thuận đề xuất thay hành vi nút giữa trước đó. Trạng thái: sửa nguồn, **chưa compile/build/test**.

## Một nơi Start

- Giữ nút lớn ghi rõ môn ở Record: đây là nơi duy nhất gọi requestWorkoutStart → quyền vị trí → đếm ngược → START.
- Nút tròn giữa dùng ic_activity cả khi chưa có phiên, không còn Play. Vai trò là Tab; hit target/ripple vẫn nằm trong CircleShape, không trả về ô vuông của tab cũ.
- Từ tab khác hoặc subview/history/offline: mở Record; có phiên thì mở phiên đó, không Resume/Pause/Start mới. Đã ở setup: không làm gì, không bắt đầu hoặc reset countdown. Chỉ nút Hủy hoặc điều hướng sang tab khác mới hủy countdown như trước.
- Xóa nhánh START khỏi policy RecordButtonAction và label Start/countdown khỏi nút điều hướng. Widget và Home CTA tiếp tục chỉ mở màn chuẩn bị theo luồng cũ.

## Giọng nói

- AudioCoachSettingsRow chung cho Record và Cá nhân: icon volume, tiêu đề/trạng thái, bánh răng tùy chọn và công tắc ngay trên hàng. Không cần mở popup để tìm nút bật/tắt, không dùng chevron thay công tắc.
- Bật/tắt cập nhật cùng audioEnabled và preference AudioCoachPreferences; tracking service dùng preference hiện có ở snapshot tiếp theo. Không tự Start một phiên hoặc tự phát câu thử.
- Bánh răng mở dialog giải thích nội dung đọc/điều kiện Trial-Premium và nút Thử giọng. Bỏ công tắc trùng trong dialog; không đổi câu mẫu hoặc ngôn ngữ giọng.
- Giữ gate quyền trong service/core; preference có thể được đặt trước buổi đầu mà không tự khởi tạo trial. Các vùng chạm gear/switch đạt kích thước hiện có của controls; có label truy cập EN/VI.

## Kiểm tra

- PSI 62 file / 0 lỗi parse; 430 mục EN/VI, XML/reference/placeholder và diff check đạt. Không phân giải kiểu/compile.
- Cập nhật 3 ca policy và 2 ca UI navigation cho hành vi mới. Thêm 1 ca UI công tắc/gear: toggle trực tiếp không mở dialog, mở tùy chọn không đổi trạng thái, bật rồi tắt giữ đúng callback. **Chưa chạy**.
- Cần thử sau build: chỉ một nút Play/Start trong Record, nav giữa từ tất cả tab/subview, nhấn khi countdown, mở phiên Pause không tự resume; công tắc hai màn đồng bộ/persist, giọng đang ghi bật/tắt theo preference và gear/Test voice.
