# Nháy màn hình khi đổi ngôn ngữ — sau APK 11:01 ngày 29/12/2026

Trạng thái: sửa nguồn, **chưa compile/build/test hoặc xác minh frame trên điện thoại**.

## Phát hiện từ mã

Đổi ngôn ngữ trước đây gọi recreate trên Android 8–12; Android 13+ mặc định cũng tạo lại Activity khi applicationLocales đổi vì manifest chưa xử lý locale/layoutDirection. UI dark được dựng trên một native theme mặc định sáng, có thể lộ nền giữa lúc thay Activity. Ngoài ra API 33+ vừa dùng LocaleManager vừa bọc context en-GB/vi-VN và có các cập nhật widget/nhãn offline lặp ở setter + Application callback. Chưa có trace frame từ máy để kết luận mọi nguyên nhân nháy.

## Thay đổi

- Main/Camera/ShareStudio/Export kế thừa LocalizedActivity, khai báo xử lý riêng `locale|layoutDirection`. onConfigurationChanged cập nhật ngôn ngữ trên Activity đang tồn tại; không chặn recreation cho rotation/font/density/uiMode như trước.
- Android 13+ giữ LocaleManager làm nguồn lựa chọn và đồng bộ Android Settings. attachBaseContext không chồng thêm locale override của app lên native configuration; tr()/plurals vẫn đọc localized resources riêng để lựa chọn có hiệu lực ngay.
- Android 8–12 lưu preference như cũ nhưng không gọi recreate. Cập nhật resources chỉ của Activity và dispatch configuration đến decor view/Compose; legacy updateConfiguration bị giới hạn ở SDK <33, không sửa locale hệ thống/toàn application.
- tr()/quantity/format/selection đọc một Compose snapshot revision. Locale thay đổi khiến các nơi đọc chữ/số tính lại, không dùng key để hủy toàn bộ cây UI. Giữ remember/saveable, tab, scroll, form và map/player hiện có; không chạy lại effect lastSaved chỉ vì language change.
- Identity gồm mode (system/vi/en) + effective locale. Activity/Application cùng báo thay đổi thì chỉ publish revision/refresh widget/nhãn map một lần. Không publish lại khi chọn đúng ngôn ngữ hiện tại. Các callback khác vẫn xóa cache resources để theo configuration mới.
- Nền native window lấy cùng màu background KinetraTheme, cấu hình qua DisposableEffect theo theme thay vì mặc định sáng hoặc tạo drawable mỗi tick GPS.
- Không tác động core/session, quyền, Pause/Resume/Finish hoặc bật/tắt GPS do đổi ngôn ngữ.

## Kiểm tra

- PSI **59 file, 0 lỗi parse**, không phân giải kiểu/compile.
- Manifest chính/debug XML hợp lệ và các Activity tương ứng có đúng locale/layoutDirection flags. Rà source không còn recreate trong AppLanguage; giữ import ComponentActivity nơi Camera dùng cast.
- Thêm LanguageTransitionTest: SDK 32 và 33, đổi en → vi → en → vi; assert cùng Activity, chữ tr() cập nhật và draft remember không mất. **Chưa chạy**.
- Cần thử sau build trên máy gặp lỗi: dark/light, chuyển nhanh Việt/Anh/Theo hệ thống, Android Settings đổi ngôn ngữ app hai chiều, có buổi đang ghi, Camera/player/widget và nhớ vị trí cuộn. Không coi kiểm tra tĩnh là bằng chứng đã hết nháy trên thiết bị.

Nguồn đã đọc: https://developer.android.com/guide/topics/resources/runtime-changes và https://developer.android.com/guide/topics/resources/app-languages .
