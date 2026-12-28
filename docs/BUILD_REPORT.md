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
