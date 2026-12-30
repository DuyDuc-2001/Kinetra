# Nháy màn hình khi đổi ngôn ngữ — sau APK 11:01 ngày 29/12/2026

## Pixel 9a sau APK 22:43 ngày 30/12 — nháy còn, tab đã giữ

User xác nhận lần đầu VI → EN vẫn nháy nhưng không còn về Home. Debug trace lưu trên máy ghi `locale_requested from=system to=en` lúc 22:44:18.208, `main_saving_state` lúc 22:44:18.298, `main_destroyed configuration=true` lúc 22:44:18.306 và `main_created restored=true` lúc 22:44:18.315; tab sau đó vẫn là 4 (Cá nhân). Hai lần đổi tiếp theo EN → VI và VI → EN đi qua `activity_configuration`, không tạo lại Activity.

Android event log ghi `wm_relaunch_resume_activity` với config mask **`2104` theo hệ 16**, tức `0x2000` layoutDirection + `0x0100` screenLayout + `0x0004` locale. Manifest của `MainActivity` trong APK chỉ khai báo `locale|layoutDirection` (`0x2004`), nên nhánh `screenLayout` chưa được Activity tự xử lý. Source mới thêm `screenLayout` riêng cho `MainActivity`, vẫn để các thay đổi cấu hình khác theo cơ chế Android thông thường. Trace `activity_configuration` cũng ghi `screenLayout` để kiểm chứng callback ở lần build tiếp theo. Cách giải mã mask dựa trên [AOSP ActivityRecord](https://android.googlesource.com/platform/frameworks/base/+/master/services/core/java/com/android/server/wm/ActivityRecord.java), [EventLogTags](https://android.googlesource.com/platform/frameworks/base/+/master/services/core/java/com/android/server/wm/EventLogTags.logtags) và hằng `ActivityInfo.CONFIG_*` trong Android SDK.

**Đã build và cài mới theo yêu cầu lúc 22:48 ngày 30/12/2026.** APK trên Pixel 9a hash `ce619b65…e8008b8`; manifest đóng gói xác nhận `0x2104`, 88 Android/JVM tests và lint pass. Lần test đầu với ngôn ngữ hệ thống VI được ghi nhận bên dưới.

**Kết quả user test:** lần đổi VI → EN không còn nháy. Trace trên Pixel 9a ghi `activity_configuration` cho VI → EN rồi EN → VI; không thấy `main_destroyed`/`main_created` giữa các thao tác hoặc event relaunch mới. Lỗi locale trên máy này được xác nhận đã hết; các ca Android khác vẫn theo checklist T01/T13.

## Pixel 9a sau APK 30/12 (review mới)

User ghi nhận lần đổi VI → EN đầu tiên chớp và về Home. Android event log gần thời điểm đó có `wm_relaunch_resume_activity`, `wm_on_destroy_called` rồi `wm_on_create_called` cho cùng MainActivity; đây là bằng chứng Activity đã relaunch, chưa chứng minh nguyên nhân nền tảng của lần relaunch. State tab chỉ nằm trong cây Compose, nên một remount không có saved state sẽ khởi tạo lại Home.

Source review mới giữ một dấu mốc Profile trong SharedPreferences riêng account ngay trước khi gọi LocaleManager. Nếu Activity hoặc cây Compose được dựng lại trong 30 giây, tab khởi tạo ở Profile và dấu mốc được tiêu thụ; điều hướng sang tab khác xóa dấu mốc. `rememberSaveable` tiếp tục giữ trạng thái khi Android cung cấp saved state bình thường. Không đổi database, phiên tập hoặc lựa chọn ngôn ngữ.

Theo quy tắc coding mới ở `AGENTS.md`, bản debug ghi mốc locale request/configuration, MainActivity create/save/destroy và tab vào `noBackupFilesDir/debug-trace/events.log`, xoay vòng một file cũ ở 256 KiB mỗi file, không ghi UID/token/nội dung buổi tập/vị trí. Mục **Chia sẻ nhật ký debug** ở Cá nhân chỉ hiện trong bản debug và gửi 64 KiB cuối theo chủ ý người dùng. Release build không ghi log chẩn đoán. Có thể đọc file đầy đủ bằng `adb shell run-as local.kinetra.dev` khi cần.

**Đã compile/build/cài mới theo yêu cầu lúc 22:43 ngày 30/12/2026.** APK mới hash `8e63de85…fe339` trên điện thoại gồm sửa nguồn và debug trace; chi tiết tại [BUILD_REPORT.md](BUILD_REPORT.md). User sẽ test VI→EN lần đầu, EN→VI, giữ Profile/tab/form/phiên đang ghi và xem debug trace; chưa khẳng định phần nháy đã hết hoàn toàn.

Trạng thái: Android compile, 88 JVM tests và lint pass; **chưa test UI locale hoặc xác minh frame trên điện thoại**.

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
