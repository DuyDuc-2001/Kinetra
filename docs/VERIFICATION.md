# Kết quả kiểm tra — 28/12/2026

**Báo cáo lịch sử:** các sửa MapLibre/Pause/GPS mới trong [PENDING_CHANGES.md](PENDING_CHANGES.md) chưa được biên dịch hoặc chạy test. Không áp dụng kết quả pass dưới đây cho các sửa mới đó.

## Cập nhật sau đợt sửa UI

UI được sửa để bám prototype, dùng Be Vietnam Pro/Lucide có notice gốc, các màn tách thành component native. Xem [UI_ALIGNMENT.md](UI_ALIGNMENT.md) và bộ ảnh trong `docs/ui-review/`.

- Visual review bằng `:app:testDebugUnitTest -PrecordUi=true --tests '*UiReviewTest'`: 3 bài đạt, 14 PNG ở 360/412 dp, sáng/tối. Đây là render Robolectric native graphics, không phải ảnh điện thoại thật hoặc kiểm tra pixel-perfect với HTML.
- `:app:assembleDebug :app:testDebugUnitTest :app:assembleRelease :app:lintDebug :app:assembleDebugAndroidTest`: đạt; 2 bài Kotlin–Rust vẫn đạt. Lint hiện 0 error, 22 warning (8 tài nguyên icon chưa dùng, 8 cảnh báo phiên bản và 6 gợi ý KTX).
- Đã kiểm tra release không chứa class `UiPreviewActivity`, fixture hoặc HTML prototype. Có 5 font TTF nguyên gốc và toàn bộ notice UI; resource optimizer đổi tên đường dẫn nên đã kiểm tra byte notice, không chỉ tên tệp.
- Release sau đợt UI khoảng 12,22 MiB cho hai ABI, chưa ký. `zipalign -c -P 16 4` đạt. Tệp APK ở các đường dẫn cũ đã được thay bằng bản UI mới.
- Đã thử emulator bằng phần mềm nhưng thiết bị vẫn offline; đã dừng tiến trình của lần thử. Nghiệm thu trên điện thoại thật vẫn còn mở.

Các kết quả dưới đây là baseline trước đợt UI; kích thước APK/lint ở bảng cũ cần đọc cùng cập nhật này.

## Lệnh và kết quả

Các lệnh Cargo chạy sau `source scripts/env.sh`. Build Android trong môi trường này có truyền proxy JVM và truststore CA hệ thống cho wrapper/Gradle; không tắt TLS. Lệnh dưới đây giữ nguyên các task đã chạy.

| Lệnh | Kết quả |
|---|---|
| `cargo test --manifest-path core/Cargo.toml --workspace --locked --offline` | 14 test phiên tập đạt, 0 lỗi |
| `cargo fmt --manifest-path core/Cargo.toml --all --check` | Đạt |
| `cargo clippy --manifest-path core/Cargo.toml --workspace --all-targets --locked --offline -- -D warnings` | Đạt, không cảnh báo |
| `cargo run --offline --release --manifest-path core/Cargo.toml -p kinetra-core --example replay -- tests/fixtures/running.json` | `Saved`, 360,00 m, elapsed/moving đều 120.000 ms |
| `cargo run --offline --release --manifest-path core/Cargo.toml -p kinetra-core --example gps_benchmark -- tests/fixtures/running.json` | 2.420 mẫu; p50 1,424 ms; p95 2,595 ms; max 5,330 ms trên Linux host |
| `android/gradlew -p android :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease :app:lintDebug :app:assembleDebugAndroidTest :app:dependencies --configuration releaseRuntimeClasspath` | Build cuối `SUCCESSFUL`, 22 giây; 130 task, 34 thực thi, 96 up-to-date |
| `Android SDK build-tools/36.0.0/zipalign -c -P 16 4 android/app/build/outputs/apk/release/app-release-unsigned.apk` | Exit 0 |
| `llvm-readelf -l` trên toàn bộ `.so` trong release | Cả 6 thư viện ARM64/x86_64 có LOAD alignment `0x4000` (16 KiB) |

Test Kotlin/JVM: **2 đạt**, 0 failure/error. Bài xuyên Kotlin → UniFFI → Rust → SQLite thực sự nạp `.so` host, replay, Pause/Resume/Finish, đóng rồi mở database và kiểm tra kết quả/tuyến/cách ly chủ sở hữu. Test còn lại kiểm tra làm tròn pace qua ranh giới phút.

## Test lõi

14 trường hợp bao gồm replay ba môn lặp lại; km split; zero-distance pace; Start/Finish/sample trùng; pause thủ công; GPS mất độc lập với pause; loại điểm nhảy/sai số lớn; auto pause/resume; jitter khi không có speed thiết bị; điểm GPS đến sau timer tick; bỏ điểm cũ trước Resume; một phiên active; bỏ phiên không vào history; stale command; cách ly người dùng; reopen/reboot không cộng khoảng gián đoạn; rollback lệnh sai; migration thêm cột giữ dữ liệu và từ chối hạ schema.

Fixture là tuyến thẳng giả lập. Test chưa chứng minh độ chính xác ngoài trời hoặc tình huống đường cua phức tạp.

## Android lint

**0 error, 12 warning**. Có 7 cảnh báo phiên bản Gradle/dependency mới hơn và 5 gợi ý dùng KTX. Dùng các phiên bản Android/Compose đã có trong cache để hoàn thành phép thử kiến trúc; chưa thực hiện đợt nâng dependency. Lint không còn cảnh báo min API của foreground service type, vector quá lớn hoặc thiếu data extraction rules.

Báo cáo chi tiết: `android/app/build/reports/lint-results-debug.html`. Báo cáo JUnit: `android/app/build/reports/tests/testDebugUnitTest/index.html`.

## Artifact

| Tệp | Dung lượng | Trạng thái |
|---|---:|---|
| `android/app/build/outputs/apk/debug/app-debug.apk` | 21.071.676 byte (~20,10 MiB) | APK phát triển, ký debug |
| `android/app/build/outputs/apk/release/app-release-unsigned.apk` | 12.471.072 byte (~11,89 MiB) | Chưa ký, chưa phát hành |
| `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | 359.677 byte (~0,34 MiB) | Đã build, chưa chạy trên thiết bị |

Release có hai ABI `arm64-v8a` và `x86_64`, mỗi ABI gồm Rust core, JNA và AndroidX graphics path. Đã kiểm tra ZIP: không có prototype HTML, fixture GPS hoặc thư viện JNA host. Kiểm tra ELF/zipalign là kiểm tra tĩnh, chưa chứng minh chạy được trên thiết bị page size 16 KiB.

Danh mục Cargo có 104 package, gồm build/test tools: [rust-dependencies.json](rust-dependencies.json). Dependency tree Android release thực tế: [android-release-dependencies.txt](android-release-dependencies.txt). Đây chưa phải SBOM đầy đủ kèm license text.

## Chưa thực hiện

- `adb devices` không có thiết bị; môi trường không có `/dev/kvm`. Chưa chạy `connectedDebugAndroidTest`, UI instrumentation hoặc nghiệm thu khóa màn hình/tắt màn hình trên điện thoại.
- Chưa đo cold/warm start, pin, PSS, camera, GPS ngoài trời, replay trace thực địa, TalkBack hoặc font scale 360/412 dp.
- Chưa chạy CI trên GitHub, cargo-audit/cargo-deny tại máy hoặc kiểm tra license đầy đủ; CI đã khai báo các kiểm tra đó. UniFFI MPL-2.0 còn chờ review theo plan.
- Chưa publish, tạo thanh toán, chốt application ID production hoặc ký release.

Đối chiếu prototype: đã mở `Kinetra_UI.html` bằng Firefox headless ở 1400×1100 và xem ảnh chụp. App hiện mới dựng nền tảng native; chưa xác nhận khớp toàn bộ bố cục trên điện thoại.
