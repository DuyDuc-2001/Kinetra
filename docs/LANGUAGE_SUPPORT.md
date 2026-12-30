# Việt / Anh và cài đặt ngôn ngữ — 29/12/2026

> **Review mới nhất sau APK 30/12/2026:** Cá nhân có nút tròn VI/EN cạnh icon theme, mở picker chỉ Tiếng Việt/English; không còn option Hệ thống hoặc hint “Áp dụng…”. Radio/badge đọc effective locale, nên mode mặc định system vẫn chọn đúng Việt/English mà không tự lưu override. Bỏ Thiết lập, language row và bộ chọn theme 3 mục; theme icon đổi giữa sáng/tối, default system nội bộ giữ nguyên đến khi user chọn. Thông báo riêng tư chuyển vào card danh sách chính. Không sửa AppLanguage/lifecycle/format/date/storage. PSI 77/0 và static resource/call sites/diff đạt; chưa compile/UI/device, chưa build lại. Mô tả ba lựa chọn/language row bên dưới là lịch sử; nghiệm thu theo T13 trong execution plan.


**Sửa sau build 11:01:** đổi ngôn ngữ tại chỗ thay recreation; locale-handling mới chưa compile/build/test. [LANGUAGE_FLICKER_FIX.md](LANGUAGE_FLICKER_FIX.md). Các ghi chép tạo lại Activity bên dưới mô tả triển khai cũ đã được thay thế.

Đã triển khai và **compile/build debug thành công ngày 29/12/2026; chưa chạy test/lint hoặc nghiệm thu thiết bị**. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

## Hành vi

- Cá nhân → Thiết lập → Ngôn ngữ mở dialog ngay trong màn hiện có. Ba lựa chọn: Theo hệ thống, Tiếng Việt, English; tên hai ngôn ngữ giữ dạng bản địa để tìm lại dễ dàng.
- Mặc định theo hệ thống, ưu tiên ngôn ngữ Việt/Anh đầu tiên trong danh sách hệ thống, dự phòng tiếng Anh. Android 13+ dùng LocaleManager/applicationLocales và locales_config, đồng bộ mục App language của Android. Android 8–12 lưu settings.language và áp configuration context cho các Activity.
- Main, Camera, ShareStudio và Export đều áp locale trước onCreate. Đổi lựa chọn tạo lại Activity; repository, SQLite, foreground GPS và phiên đang ghi giữ nguyên. Không gửi Pause/Resume/Finish, không hỏi lại toàn bộ quyền lần đầu.
- Tài nguyên mặc định `values/strings.xml` là tiếng Anh; `values-vi/strings.xml` là tiếng Việt. Có 410 mục song song (401 string + 9 plurals), gồm nhãn/talkback, trạng thái/lỗi, camera/calendar, offline, story/recap/chia sẻ, widget và thông báo. Các template dùng tham số vị trí, không tìm/thay văn bản hiển thị.
- Lịch giữ thứ Hai đầu tuần, đổi nhãn thứ/tên tháng/ngày trong tuần theo locale. Dấu thập phân đổi theo ngôn ngữ; km, pace, timezone và ngày ISO đã lưu không đổi. Android plurals xử lý đếm buổi/tệp và thời lượng.
- Widget đặt toàn bộ nhãn bằng RemoteViews tại runtime để Android cũ không dùng nhầm locale của launcher. Cập nhật khi đổi ngôn ngữ trong app hoặc application nhận configuration change, ngoài các cập nhật dữ liệu hiện có.
- Audio Coach và nút thử giọng dùng locale ứng dụng. Nếu đổi ngôn ngữ khi service đang chạy, coach dừng hàng giọng cũ và đổi giọng ở snapshot tiếp theo, không phát lại kilomet cũ hoặc Pause GPS. Việc đọc phụ thuộc gói giọng TTS đã cài trên thiết bị.
- Thông báo đang ghi dùng locale hiện tại khi cập nhật tiếp (nhịp cập nhật tối đa khoảng 5 giây). Tên kênh tracking được cập nhật cùng notification. Lý do giới hạn tải offline lưu resource key bền thay vì dùng chuỗi đã dịch làm điều kiện logic.

## Dữ liệu không dịch lại

Ghi chú, tên vùng đã lưu, tên tỉnh/thành do Geocoder trả về, ảnh/video/file recap đã xuất, credit/giấy phép gốc và tên địa danh từ provider không được tự sửa. Các lỗi chuỗi đã phát ra trong state trước lúc đổi ngôn ngữ có thể giữ ngôn ngữ cũ đến khi được đóng hoặc phát lại. Geocoder vẫn dùng locale cố định cho khóa nhận diện vùng; không đổi khóa vùng theo ngôn ngữ UI.

## Kiểm tra tĩnh và phần chờ

- Kotlin PSI: 45 file, 0 lỗi parse; **không phân giải kiểu, không biên dịch**.
- XML tài nguyên/manifest hợp lệ; không trùng tên resource, đủ cặp EN/VI, tham số template khớp; 400 tham chiếu string/plurals trong nguồn chính đều tồn tại. PSI không còn literal tiếng Việt có dấu trong nguồn Kotlin chính. Đã rà thêm các nhãn không dấu như Xong/Trang sau/TB và nhãn lịch.
- Đã thêm 6 ca Robolectric trong AppLanguageTest cho EN/VI, decimal, weekday/month, plurals, percent template, persistence/fallback; **chưa chạy**. Không dùng kết quả test/build cũ để xác minh mã mới.
- Cần kiểm tra sau khi người dùng yêu cầu build: Android 8–12 và 13+, OS App language hai chiều, đóng/mở app, đổi ngôn ngữ trong lúc ghi, font lớn/English labels dài, widget launcher, cả hai giọng TTS, file Story/Recap xuất và hoạt động với mạng yếu.

Nguồn API đã đọc: https://developer.android.com/guide/topics/resources/app-languages . Không thêm AppCompat/dependency hoặc đổi application ID.
