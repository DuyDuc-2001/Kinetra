# Một nút Start và công tắc giọng nói trực tiếp — sau APK 11:01 ngày 29/12/2026

> **Review mới nhất sau APK 30/12/2026 (`fa035a28…`):** thay subtitle trạng thái bằng icon loa bật/tắt ở row/tiêu đề dialog. Bỏ dòng Thông báo mỗi kilomet + trạng thái và Switch trong dialog; nút Xong thành Bật/Tắt (hành động ngược trạng thái), toggle/persist qua callback hiện có, giữ dialog mở để nút/icon đổi ngay. Thử giọng thành icon micro 48 dp với contentDescription; vẫn gọi TTS preview, không xin quyền microphone/thu âm, không đổi preference. VI/EN dùng “mỗi kilomet”, phần đạp xe xuống đoạn mới. Status vẫn có stateDescription cho TalkBack. Cập nhật UI test cũ, chưa chạy; PSI 77/0 và XML/locale/reference/diff đạt, chưa compile/build/device. Các mô tả switch trực tiếp hoặc switch trong dialog phía dưới là lịch sử.


> **Cập nhật source 30/12/2026:** user đổi yêu cầu giọng nói: hàng điều hướng có chevron, bấm mở dialog có Switch ON/OFF + Thử giọng + Xong. Phần mô tả switch trực tiếp/gear dưới đây là lịch sử và đã được thay thế. Record và Cá nhân dùng `SettingsRow` chung, bấm hàng không tự bật/tắt; dialog gọi `setAudioEnabled` để cập nhật cả state và preference. Câu thử và điều kiện Trial/Premium không đổi. Cập nhật test UI từ switch/gear sang mở tùy chọn và phản ánh trạng thái; test chưa chạy, source chưa compile/kiểm thử Android, không build APK. Theo dõi nghiệm thu tại T13 trong [kế hoạch](../KINETRA_EXECUTION_PLAN.md).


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
