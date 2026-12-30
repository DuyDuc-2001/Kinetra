# T01–T05 Android build và cài Pixel 9a — 30/12/2026

## APK tích lũy sau sửa mask relaunch — 22:48, 30/12/2026

Theo yêu cầu user, build từ HEAD `b51a3fd` + working tree hiện tại. `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` **BUILD SUCCESSFUL** (JDK 17; log `.tools/t01-t05-screenlayout-build.log`). Android/JVM **88/88 pass**, lint **0 errors, 190 warnings**. Rust `buildRust` up-to-date, không chạy lại Rust tests trong lượt này.

- APK: `android/app/build/outputs/apk/debug/app-debug.apk` — **67.773.507 byte**, SHA-256 `ce619b65413d7a3e5744e646eeb9d9e51c7643bf421b5b651267c647be8008b8`.
- Manifest đã đóng gói xác nhận `MainActivity.configChanges=0x2104`; chữ ký v2 và `zipalign -c -P 16 4` pass.
- `adb -s 5A021JEBF09382 uninstall local.kinetra.dev` **Success**, `adb install` APK mới **Success**; `pm path` thấy package, firstInstallTime **22:48:15**. Đây là cài mới, dữ liệu app cũ đã xóa; chưa test nâng cấp database.
- Chưa tự mở app hoặc thử VI → EN sau cài, dành lượt đầu cho user test. T01/T13 IN_PROGRESS, G1 NOT_READY. Không commit/push.

**Device feedback sau cài:** user xác nhận lần đổi VI → EN đã ổn, không còn nháy. Debug trace trên Pixel 9a ghi `activity_configuration` cho VI → EN và EN → VI, không có destroy/create MainActivity hoặc event relaunch mới trong lần thử. Đây là xác nhận lỗi locale riêng; T01/T13 còn tiêu chí nghiệm thu khác, G1 vẫn NOT_READY.

## APK trước sửa mask relaunch (lịch sử)

## APK tích lũy sau sửa locale và thêm debug trace — 22:43, 30/12/2026

Theo yêu cầu user, build từ HEAD `b51a3fd` + working tree hiện tại. `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` **BUILD SUCCESSFUL** (JDK 17; log `.tools/t01-t05-locale-debug-build.log`). Android/JVM **88/88 pass**, 0 skipped; lint **0 errors, 190 warnings**. Rust `buildRust` up-to-date, không chạy lại Rust tests trong lượt này.

- APK: `android/app/build/outputs/apk/debug/app-debug.apk` — **67.773.507 byte**, SHA-256 `8e63de8589f2995bcf9e96ad089b72ef36ed5091931f28109559bedeb98fe339`.
- Chữ ký APK v2 và `zipalign -c -P 16 4` pass; package `local.kinetra.dev`, version `0.1.0`/code 1, minSdk 26/targetSdk 36.
- `adb -s 5A021JEBF09382 uninstall local.kinetra.dev` **Success**, sau đó `adb install` APK mới **Success**. `pm path` thấy package, `dumpsys package` ghi firstInstallTime **22:43:02**. Đây là cài mới, dữ liệu app cục bộ cũ đã bị xóa; không chứng minh nâng cấp database.
- Đã bao gồm giữ đích Profile khi locale gây relaunch/remount và `DebugTrace` lưu log giới hạn dung lượng trong `noBackupFilesDir/debug-trace` theo account, có nút chia sẻ trên bản debug. **Chưa tự mở app hoặc test VI→EN trên UI** để user kiểm tra; chưa xác nhận hết chớp/reset. T01/T13 IN_PROGRESS, G1 NOT_READY. Không commit/push.

## APK trước sửa locale (lịch sử)

Theo yêu cầu user, build tích lũy từ HEAD `b51a3fd` + working tree hiện tại. `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` **BUILD SUCCESSFUL** (JDK 17, Rust 1.88, NDK r27c, SDK 36). Lần thử `--offline` dừng ở dependency chưa cache; chạy có mạng resolve thành công. Vòng đầu lint nêu 2 lỗi, đã sửa kiểm tra quyền Fused Location ngay trước request và chuyển `windowLightNavigationBar` sang `values-v27`; vòng cuối pass. Log cuối: `.tools/t01-t05-final-build.log` (bị gitignore).

- APK: `android/app/build/outputs/apk/debug/app-debug.apk` — **67.773.507 byte**, SHA-256 `fadffcdf7102a16481ae3ca17561a1ac1298dea5617cb2adf16d0316fd32b703`.
- Debug signing v2 và `zipalign -c -P 16 4` pass; package `local.kinetra.dev`, version `0.1.0`/code 1, `minSdk 26`, `targetSdk 36`; Rust `arm64-v8a` và `x86_64` nằm trong APK.
- Rust workspace **70/70 tests pass** (65 cũ + 4 wire + 1 offline offer). Android/JVM **88/88 pass**, 0 skipped, 21 suites. Lint **0 errors, 185 warnings**. Các warning còn cần review riêng, không được xem là nghiệm thu device.
- `adb -s 5A021JEBF09382 install -r` **Success** trên Pixel 9a (Android API 37, ARM64). Máy không có package trước lúc cài nên đây là **cài mới**, chưa chứng minh nâng cấp dữ liệu cũ. `am start -W` MainActivity **Status: ok / COLD**, process còn sống và Activity ở foreground; không thấy AndroidRuntime fatal cho package trong log được kiểm tra. Chưa nghiệm thu GPS ngoài trời, account switch/login Firebase Google/Facebook thật, camera/media, offline map, quyền/IME, background/lockscreen hay session dài.
- T02–T04 mới có draft contract, đề xuất migration và Rust wire envelope; **chưa có sync nhật ký hoặc owner migration thật trong APK**. T05 mới chuyển một rule offline offer qua FFI, chưa xong toàn bộ rà nghiệp vụ. G1 vẫn NOT_READY. Không commit/push.

## Build trước đó (lịch sử)

# Build tích lũy theo yêu cầu — 30/12/2026

> Source sửa sau APK15:54: icon nút giữa navigation đã tách nền thành glyph alpha, nền theo surface thanh điều hướng; chưa compile/build.

**APK mới nhất: 30/12/2026 15:54:59 (UTC+7)** — `:app:assembleDebug :app:testDebugUnitTest` **BUILD SUCCESSFUL**, vòng cuối 10 giây (46 tasks:8 executed/38 up-to-date). Baseline `25826b6` + các sửa tích lũy chưa commit. Rust host/ARM64/x86_64, UniFFI và Android đã biên dịch trong các vòng kiểm thử của lượt này.

- File chuẩn: `android/app/build/outputs/apk/debug/app-debug.apk`, **65.585.915 byte** (~62,55 MiB).
- SHA-256: `316f12f5b03360d89926af897f1ed8531e0e87ad99e79649ee2d99f36ba67cd4`.
- `apksigner verify` v2 pass; `zipalign -c -P 16 4` pass. Rust ABIs: arm64-v8a/x86_64. AppId `local.kinetra.dev`, version0.1.0/code1, debug signing giữ nguyên.
- Bao gồm toàn bộ source sau APK15:11: logo ở mọi runtime/launcher/status bar và icon giữa navigation; VI/EN toggle trực tiếp; viền shutter photo xanh2dp; live gallery/xem video/xóa media; publicVersion lockscreen và bỏ icon bộ môn notification; body profile onboarding/settings/validation và calo model1 theo cân nặng chốt lúc Start.
- **65 Rust workspace tests pass**; **14 Android/JVM tests pass**: BodyProfileFormTest3 +WorkoutNoticePolicyTest8 +WorkoutNotificationsTest3. Compose test kiểm tra inline error, đủ4mục mới Save, skip draft sai và parser; dialog thao tác qua accessibility semantics (touch/window routing vẫn cần test thiết bị). Lượt đầu phát hiện test click dialog Robolectric chưa thực thi đúng; đã sửa cách đồng bộ/thao tác test và rerun pass, không bỏ qua test lỗi. PublicVersion/RemoteViews tests chạy lại với layout không icon môn mới.
- Schema6 additive; bản cũ schema5 không mở ngược database đã nâng cấp. Buổi cũ giữ calorie model0; buổi mới model1, snapshot cân nặng/model version. Xem [BODY_PROFILE_REVIEW.md](BODY_PROFILE_REVIEW.md).
- Log build/test cuối: `.tools/apk-current-build.log`; Rust `.tools/body-core-tests.log`. Không chạy toàn bộ Gradle/Compose suite, lint hoặc cài điện thoại. Chưa nghiệm thu first-entry quyền/IME/rotate/namespace thật, GPS nền/live media hoặc OEM lockscreen; không khẳng định đã giải quyết cài đặt ẩn màn hình khóa trên máy user. T13 CODE_READY/T14 IN_PROGRESS/release NOT_READY. Không commit/push.

## APK logo15:11 (lịch sử)

> Build thành công 11 giây; APK62.051.232byte, SHA256 `e3a3183244a84c9bd5dc0345ad3bb8266acfc0004d5c9575461b33cf24af3ba0`. Đã được thay bằng bản15:54 ở đường dẫn chuẩn.

## Bản build notification trước (lịch sử)

> **APK: 30/12/2026 15:07 (UTC+7)** — build thành công trong 56 giây, 38 tasks (12 executed/26 up-to-date). Đã bao gồm UI Audio mới, header VI/EN/chuông, bỏ Thiết lập, notification PUBLIC và native compact/expanded/Chronometer/actions/saved routing.
>
> File: `android/app/build/outputs/apk/debug/app-debug.apk`; **61.498.387 byte**; SHA-256 `9f3f2501f45339f6a169973f0457bacbc3f2b32b1a9f51d920c913993443d70e`. Chữ ký APK v2 và zipalign 16 KiB pass. **11 Android JVM tests pass** (8 policy + 3 Robolectric/RemoteViews, SDK 35); log `.tools/notification-tests.log`. Chưa cài/thử trên điện thoại, chưa nghiệm thu lock screen/OEM; T13/T14 chưa DONE. Không commit/push.

## Bản build trước (lịch sử)


`:app:assembleDebug` **BUILD SUCCESSFUL**, lần cuối 42 giây, 38 task (16 thực thi/22 up-to-date). Baseline Git `6939f62` cộng các source changes tích lũy chưa commit. Rust host/ARM64/x86_64 và UniFFI được sinh/build trong lượt này; phần Kotlin, resources và APK đều biên dịch/đóng gói thành công.

- APK chuẩn: `android/app/build/outputs/apk/debug/app-debug.apk` — **61.482.801 byte** (~58,63 MiB).
- SHA-256: `fa035a28eb10cd5ceefe58ec27a48475261ae24609cc98be1fdf434a35b8e8b0`.
- App ID giữ `local.kinetra.dev`, version `0.1.0` / code `1`; debug signing hiện có. APK chứa Rust cho `arm64-v8a` và `x86_64`.
- `apksigner verify`: exit 0; `zipalign -c -P 16 4`: exit 0. Metadata output đã kiểm tra. Không cài app hoặc ghi đè dữ liệu điện thoại.
- Bao gồm toàn bộ source tích lũy: Rust analytics/calendar/trial và account/commerce foundation; Fused Location + GPS fallback, raw display marker/camera tween; Calendar Tuần/Tháng và ảnh tuần lớn; ON/OFF và Thử giọng trong dialog; bỏ menu Widget ở Cá nhân; bỏ secure flags Story/Recap/Export; video TextureView; popup hồ sơ gọn và icon sửa avatar.
- Compiler/build fixes: import `java.util.Properties` tường minh trong Gradle để tránh tên extension `java` che namespace; pin Firebase BoM **34.18.0** vì BoM 35.3.0 chọn Auth 25.0.0 có metadata Kotlin 2.4 không tương thích compiler 2.2. Không dùng cờ bỏ kiểm tra metadata. Đã tải dependency thiếu qua proxy môi trường và truststore TLS hệ thống; không lưu proxy/secret vào source.
- Warning còn lại: system bar colors/onActivityResult deprecated, tên callback MapLibre; native strip giữ nguyên `libdatastore_shared_counter.so`/`libkinetra_core.so`; thiếu ktlint chỉ làm bỏ auto-format binding. Các warning này không chặn build.
- Lượt này không chạy Gradle unit/Compose test/lint hoặc test thiết bị. Các test host trước đó không tự trở thành test SDK thật. Google/Facebook/Play/backend thật vẫn thiếu cấu hình/kiểm chứng như T10; APK pass không hoàn tất T01/T13/T14/T15 hoặc các cổng release.
- Log: `.tools/apk-current-build.log`. Các báo cáo source review trước ghi “chưa compile/build” là trạng thái lịch sử; source được đóng gói ở APK/hash này đã compile, còn hành vi/device acceptance chưa đạt.

---

# Build tích lũy: media, bản đồ, GPS trước Start, hồ sơ và icon — 29/12/2026

`:app:assembleDebug --offline` **BUILD SUCCESSFUL ngay lần đầu**: 16 giây; 38 task, 12 chạy/26 up-to-date. Rust/native không đổi và được dùng lại từ build trước. Toàn bộ nguồn Android mới và tài nguyên song ngữ/icon PNG đã biên dịch, đóng gói.

- APK đường dẫn chuẩn: `android/app/build/outputs/apk/debug/app-debug.apk` — **60.662.864 byte** (~58 MiB hiển thị).
- SHA-256: `9d862244c313469d82e1ceb6e6451063c653bd9cdddf9d43b770ace0503fc664`.
- `apksigner verify`: exit 0. `zipalign -c -P 16 4`: exit 0.
- Gồm các sửa sau APK trước: khung viewer/footer media, credit ⓘ/map theme/sport marker, nút giữa Start và ripple tròn, popup Settings vị trí và preview GPS, chỉnh tên/ảnh hồ sơ, bỏ Nhịp tập luyện và ba icon PNG gốc.
- Không chạy unit test/lint, không cài/mở app trên điện thoại, không nghiệm thu hành vi. Build pass không thay thế kiểm tra viewer/GPS/Settings/ảnh và icon trên thiết bị.
- Chỉ còn warning cũ về system bar deprecated và tên tham số override MapLibre. Không sửa thêm nguồn sau APK này. Log: `.tools/apk-current-build.log`.

---

# Build offline map + Việt/Anh — 29/12/2026

`:app:assembleDebug --offline` **BUILD SUCCESSFUL** (lần build lại: 26 giây, 38 task: 6 chạy, 32 up-to-date). Rust host/ARM64/x86_64 và UniFFI đã sinh/biên dịch. Tài nguyên hai ngôn ngữ, offline WorkManager/Geocoder và Android Kotlin được đóng gói thành công.

- APK: `artifacts/Kinetra-debug-20261229-offline-VI-EN.apk` (60.662.781 byte, khoảng 57,85 MiB), ký debug; gồm các thay đổi tích lũy trên working tree hiện tại.
- SHA-256: `6e72b5389fb85fd3968b857ae1ac559bb8088d1899cf7a78e74d748d25a61c20`.
- `apksigner verify` và `zipalign -c -P 16 4` đạt. Không cài lên thiết bị, không chạy unit test/lint hay nghiệm thu chức năng trong lần này.
- Compiler phát hiện và đã sửa: thiếu import Compose Canvas trong Camera; import matchParentSize không hợp lệ trong avatar; nullable callback MapLibre, constructor LatLngBounds nội bộ (chuyển sang Builder), camera target nullable trong offline picker.
- Còn warning API màu system bar deprecated và tên tham số override MapLibre; không chặn đóng gói. Log: `.tools/apk-current-build.log`.
- Các ghi chú chưa compile/build bên dưới hoặc trong tài liệu đợt review là trạng thái lịch sử; bản nguồn hiện đã compile/build. Test và thử nghiệm thực địa vẫn chưa chạy.

---

# Build và cài bản sửa review — 28/12/2026

`:app:assembleDebug` **BUILD SUCCESSFUL** với Rust 1.88.0, NDK r27c và JDK 17. Build đã sinh lại UniFFI cùng thư viện ARM64/x86_64, sau đó biên dịch toàn bộ thay đổi camera review, media inset, nối GPS/metrics, zoom tuyến và thanh điều hướng chỉ còn icon.

- APK: `android/app/build/outputs/apk/debug/app-debug.apk` (54.037.519 byte).
- SHA-256: `3b7832be1fc934475523997099246d1042c0cbc4aa18b6c5c18eded7dafec643`.
- `apksigner verify` đạt bằng APK Signature Scheme v2; `zipalign -c -P 16 4` đạt.
- `adb install -r` thành công trên Pixel 9a `5A021JEBF09382`. Package đã xác minh: `local.kinetra.dev`, version name `0.1.0`, version code `1`, target SDK 36.
- Chỉ chạy task build APK và kiểm tra tĩnh `git diff --check`; chưa chạy unit test/lint và chưa mở app để nghiệm thu luồng thực tế.

---

# Build debug M3/M5 và trạng thái sau build — 28/12/2026

Lần build mới nhất theo yêu cầu chỉ build APK: `:app:assembleDebug` **BUILD SUCCESSFUL**. Rust host + ARM64/x86_64 và UniFFI được sinh/biên dịch; Android CameraX/Media3/WorkManager và các màn M3/M5 biên dịch thành công. Đã sửa các lỗi import R, coroutine launch và phạm vi summaryValues được compiler phát hiện.

- APK cục bộ: `artifacts/Kinetra-debug-20261228-M3-M5.apk` (55714881 byte), debug signed.
- SHA-256: `735e3d38c27a8971f8d23c48045672a664913dda523c0b1640604611218c1ce5`.
- `apksigner verify` và `zipalign -c -P 16 4` đạt. Không chạy test/lint, không cài app, không nghiệm thu tính năng trên máy trong lần này.
- **Sau build đã sửa thêm luồng popup quyền lần mở đầu. Sửa đổi quyền này chưa compile/build lại**; APK trên chưa chứa thay đổi quyền mới.
- APK/cache/toolchain được gitignore, không commit lên Git. Các số test/lint bên dưới thuộc lần build cũ, không xác minh mã M3/M5 hiện tại.

---

# Build debug sau đợt sửa bản đồ/Pause/GPS — 28/12/2026

Người dùng đã yêu cầu build chung. Các bước sau đã chạy trên mã mới, gồm bản đồ MapLibre/OpenFreeMap, counter thời gian tập và chặn tuyến đứng yên.

| Kiểm tra | Kết quả |
|---|---|
| Rust workspace tests | 19 đạt, 0 lỗi |
| Kotlin–Rust tests | 2 đạt, gồm counter thời gian khi Pause/Resume và reopen SQLite |
| Geometry bản đồ | 4 đạt, gồm tách GPS segment, tọa độ lỗi, điểm đơn và thứ tự longitude/latitude |
| `:app:assembleDebug` | Đạt; UniFFI được sinh lại, Rust build cho ARM64/x86_64 |
| `:app:lintDebug` | 0 error, 26 warning: phiên bản dependency, resource chưa dùng, gợi ý KTX và touch/accessibility của MapView |
| APK signature | `apksigner verify` đạt |
| ZIP alignment | `zipalign -c -P 16 4` đạt |

Đã sửa một lỗi literal số thực trong test Rust (`.001` → `0.001`) được phát hiện khi chạy test. Không có lỗi biên dịch Kotlin của bản đồ mới.

APK cài thử: `android/app/build/outputs/apk/debug/app-debug.apk`, 49.212.967 byte (~46,93 MiB), hai ABI, ký debug. ID ứng dụng vẫn là `local.kinetra.dev`.

SHA-256:

```text
33d07041bd9e09984d9fc145f50f248d2d8e464d00abdddcb7e27e9049ea055f
```

Lệnh đã chạy:

```bash
source scripts/env.sh
cargo test --manifest-path core/Cargo.toml --workspace --locked --offline
android/gradlew -p android :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Gradle dùng proxy và truststore của môi trường để tải dependency mới; không tắt TLS. Không tạo release mới, không publish, không kích hoạt CI.

Đã thấy điện thoại kết nối qua ADB nhưng chưa cài đè hoặc khởi động app trên điện thoại. Vì vậy, tải tile/render GPU thực tế, trải nghiệm Pause trên UI/notification và đo GPS ngoài trời vẫn cần người dùng cài bản mới để kiểm tra. Các test đã đạt không thay thế nghiệm thu thực địa. Chưa chạy lại bộ ảnh review; các ảnh cũ không phải bằng chứng bản đồ đường phố đã render trên thiết bị.

Sau build này, tiếp tục giữ quy tắc chỉ build khi người dùng yêu cầu.
