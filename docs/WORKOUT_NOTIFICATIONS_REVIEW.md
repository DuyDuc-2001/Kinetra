# Thông báo buổi tập — native theo mẫu đã chốt

**30/12/2026 · T13/T14 · source đã triển khai, compile/build APK thành công; 11 Android JVM tests pass, chưa nghiệm thu thiết bị.** Mẫu [Kinetra_Notifications_Preview.html](../Kinetra_Notifications_Preview.html) đã được user review và yêu cầu đưa vào app. Backlog duy nhất: [KINETRA_EXECUTION_PLAN.md](../KINETRA_EXECUTION_PLAN.md).

## Native đã nối

- `WorkoutNotifications.kt` là adapter Android, dùng `DecoratedCustomViewStyle` + RemoteViews thu gọn 48 dp và mở rộng 215 dp. Android cung cấp header/logo/thao tác mở rộng; không tự lặp tên app, “Buổi tập đang diễn ra” hoặc cảnh báo GPS phía dưới. Các nút riêng nằm trong RemoteViews mở rộng; không thêm action native trùng, trừ khi phải fallback BigText.
- Logo nhỏ là `ic_notification` Kinetra gốc. Icon môn lấy panel của PNG gốc, không sửa/recolor artwork; bitmap gửi sang SystemUI được giới hạn 64×64, không gửi toàn sprite nhiều MB mỗi lần. Font Be Vietnam Pro có sẵn; màu day/night theo hệ thống/SystemUI để đảm bảo tương phản, không ép theme Compose lên card hệ thống.
- “Đang tập”, “Tạm dừng”, “Đã hoàn thành”; chỉ trạng thái trên có GPS yếu/mất/đang tìm khi đang tập. Không thêm câu GPS lặp dưới số liệu. Dữ liệu từ `ActivitySnapshot` Rust, không dùng số mẫu HTML.
- Quãng đường/thời gian tập lớn, hàng phụ pace/tốc độ/kcal, di chuyển/tạm dừng. **Pace hiện có trong Rust là pace trung bình trên moving time**, nên native ghi “Pace TB”, không đặt nhãn sai “hiện tại”. Đạp xe có tốc độ hiện tại và TB. Chỉ hiển thị đổi đơn vị/format, không tính lại metric hoặc thay filter trong Kotlin.
- Chronometer RemoteViews dùng activeMs + monotonic clock, tự chạy tại host mỗi giây khi Recording; pause/save dừng và hiển thị counter thật. Không phải publish toàn notification mỗi giây: số liệu khác refresh tối đa mỗi 5 giây, đổi phase cập nhật ngay. Unknown activeMs ở dữ liệu cũ vẫn là “—”, không đoán pause=0. Di chuyển không cộng với tạm dừng để thành active time; paused=elapsed−active như core/UI hiện có.
- Pause/Resume đi qua TrackingService/Core như cũ. Token Android ổn định qua timer refresh, thay khi đổi phase/session; có nonce cho mỗi instance service. Một token chỉ được consume một lần, lỗi chưa đổi phase có thể retry. Token cũ từ chu kỳ pause/resume trước, session khác hoặc service cũ bị bỏ qua. Core vẫn quyết định state và idempotence.
- Kết thúc chỉ hiện khi paused, mở MainActivity xác nhận lưu/bỏ, không finish trực tiếp từ lock screen. Chỉ sau snapshot SAVED đã persist, service gỡ foreground notification và post bản hoàn thành độc lập, không ongoing; discard không post. Chạm bản hoàn thành mở đúng buổi lưu trong namespace hiện tại, chỉ khi ID có trong history. Chạm bản active mở đúng phiên hiện tại, không Start/Resume tự động. Extra đã xử lý được xóa để không replay khi Activity recreation.
- Nếu không dựng được ảnh/layout custom, dùng BigText chuẩn cùng chỉ số và action hợp lệ; lỗi permission notification không undo lưu hoặc pause tracking. RemoteViews inflate ở SystemUI vẫn phải thử thật; fallback source không tự phát hiện mọi lỗi renderer/OEM bên ngoài process.

## Quyền và màn hình khóa

Đã bỏ UI/state/callback/preference branch “Thông báo riêng tư”. Notification luôn PUBLIC, channel mới PUBLIC; giữ ID `tracking`, importance LOW và lựa chọn user của channel cũ. Không xóa/tạo lại channel hay đổi ID để lách việc user tắt. Request foreground display IMMEDIATE để tránh trì hoãn notification ban đầu trên các Android hỗ trợ.

Service kiểm tra quyền POST_NOTIFICATIONS, app-level allowed, channel NONE và channel lockscreen PRIVATE/SECRET khi refresh. Khi phát hiện bị chặn/che, LiveScreen có cảnh báo và nút Settings tương ứng; không dừng GPS, timer hoặc session. Không tự hỏi lại quyền mỗi lần Start. Kênh/app bị tắt mở đúng trang Settings, có fallback app-notification settings nếu intent channel không dùng được.

**Chưa kết luận nguyên nhân lock-screen ẩn trên điện thoại user.** Source PUBLIC không thể bật lại quyền bị từ chối, override lựa chọn ẩn thông báo của user, cài đặt silent-notification/global lock-screen hoặc hành vi OEM không query được. Android có thể thu gọn card, thay header/bo góc và yêu cầu mở khóa trước action. HTML không cam kết pixel-identical với SystemUI.

## Bằng chứng đã có

- **8 JVM policy tests pass**, compile/run riêng bằng cached Kotlin compiler/JUnit trong `/tmp`, không Gradle/app: elapsed/active/pause, legacy unknown, base sau reboot, button ổn định qua tick, chống double tap, stale phase/session, retry lỗi và nonce service mới.
- **23 Rust session tests pass**: `cargo test --manifest-path core/Cargo.toml -p kinetra-core --test session --locked --offline`. Core không sửa trong lượt này; regression bao gồm counter pause, GPS mất/yếu và recovery.
- **Kotlin PSI 81 files / 0 parse errors**, không type-resolution/compile Android.
- XML và EN/VI key/placeholder/reference checks; RemoteViews chỉ dùng LinearLayout/ImageView/TextView/Button/Chronometer, IDs chung và riêng khớp source; compact 48 dp, tổng chiều cao cố định expanded 215 dp. Điều này không chứng minh font/layout thực tế trên SystemUI.
- Đối chiếu cached AndroidX Core 1.15.0 có setCustomContentView/setCustomBigContentView/setForegroundServiceBehavior và FOREGROUND_SERVICE_IMMEDIATE. PNG/font/logo gốc không sửa.
- **3 Robolectric SDK 35 tests pass** trong `WorkoutNotificationsTest.kt` (public/legacy/weak/paused/saved/Chronometer), cùng **8 policy tests pass** qua `:app:testDebugUnitTest`. RemoteViews đã inflate trong Robolectric; không thay test SystemUI/màn hình khóa thật.
- Mẫu HTML trước đã render desktop tối/GPS yếu và mobile sáng/đạp xe/GPS yếu bằng Firefox; đó là bằng chứng prototype, không phải native screenshot.

## Nghiệm thu còn thiếu

Compile/resources/build và policy + SDK/RemoteViews tests đã pass. Còn thử trên máy thật: notification drawer/lock screen mở và thu gọn; VI/EN, day/night, 360/412 dp, font scale lớn, dài >1h; ba môn, đứng yên/GPS yếu/mất và phục hồi; Pause/Resume nhanh, nhấn lặp/stale, sửa từ trong app; kill/recover/reboot; save chỉ post sau commit, discard không post; saved tap/Activity rotate không mở nhầm phiên/account; permission deny/grant, channel tắt/LOW/private, OEM global lock rules, Settings return, audio/background/screen off và pin.

User đã yêu cầu build sau lượt source: APK debug build thành công (xem [BUILD_REPORT.md](BUILD_REPORT.md)), chữ ký/zipalign pass. Không cài app, push hoặc deploy. T13 giữ CODE_READY, T14 IN_PROGRESS và release vẫn NOT_READY.

API tham chiếu: [custom layouts và giới hạn Android](https://developer.android.com/develop/ui/views/notifications/custom-notification), [RemoteViews](https://developer.android.com/reference/android/widget/RemoteViews), [quyền notification/FGS](https://developer.android.com/develop/ui/views/notifications/notification-permission), [channels và lựa chọn user](https://developer.android.com/develop/ui/views/notifications/channels).


## Review màn hình khóa sau APK 15:11

User xác nhận notification drawer chạy nhưng lock screen chưa hiện. Chưa có model/Android/cấu hình keyguard, nên không coi LOW là nguyên nhân đã xác nhận. Source tiếp theo thêm publicVersion native chuẩn cùng summary/action, cho SystemUI dùng public counterpart, không phụ thuộc custom RemoteViews ở nhánh này. Đây không phải widget riêng và không override quyền lock screen.

Kênh NEW dùng DEFAULT, sound=null/vibration=false; ID tracking giữ nguyên, Android không nâng importance kênh cũ. Với LOW/MIN app cảnh báo khả năng silent notifications bị ẩn và mở Settings để user kiểm tra lock screen/importance/global silent rules. Không thay ID/xóa channel để lách lựa chọn cũ. Bản source này chưa compile/build/device; test publicVersion đã cập nhật chưa chạy, không dùng kết quả 11 test của APK cũ làm bằng chứng cho sửa mới.


### Review bỏ icon bộ môn

Theo user duyệt 30/12: compact/expanded đã bỏ ImageView bộ môn và margin đi kèm; bỏ sport bitmap/cache ở renderer. Chỉ còn icon ứng dụng của SystemUI và tên môn bằng chữ, cho recording/paused/completed; publicVersion/fallback cũng không thêm icon môn. Icon bộ môn trong app không đổi. Chưa compile/build/device, kiểm tra XML/Kotlin syntax/reference/diff.


### Build tích lũy15:54

Native/publicVersion/icon mới/không icon bộ môn đã compile+build APK; 11 tests policy/RemoteViews/publicVersion pass lại cùng 3body form tests. Các dòng chưa compile của lượt source phía trên là lịch sử. Chưa nghiệm thu SystemUI/lockscreen/OEM thật; chi tiết BUILD_REPORT.
