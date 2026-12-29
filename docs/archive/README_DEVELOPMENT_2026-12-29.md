> **Bản lưu lịch sử README trước khi biên tập ngày 29/12/2026.** Nội dung bên dưới ghi các đợt phát triển trước, có thông tin đã cũ; chỉ sửa đường dẫn tương đối để tiếp tục truy cập. Không dùng như trạng thái mới nhất hoặc checklist nghiệm thu. Hướng dẫn hiện hành: [DEVELOPMENT.md](../DEVELOPMENT.md). Backlog: [KINETRA_EXECUTION_PLAN.md](../../KINETRA_EXECUTION_PLAN.md).

# Kinetra

**Build theo yêu cầu người dùng:** bản debug mới đã build với MapLibre/Pause/GPS đứng yên; 19 test Rust và 6 test JVM đạt. Xem [báo cáo build](../../docs/BUILD_REPORT.md) và [các phần còn chờ nghiệm thu](../../docs/PENDING_CHANGES.md). Các lần build tiếp theo vẫn cần người dùng yêu cầu; CI không tự build khi push.

Ứng dụng Android native Kotlin/Compose, lõi Rust dùng chung qua UniFFI. Đặc tả: [Kinetra_Plan.md](../../Kinetra_Plan.md) v1.3. Tham chiếu thiết kế: [Kinetra_UI.html](../../Kinetra_UI.html), [Kinetra_Brand.html](../../Kinetra_Brand.html). Tài liệu gốc được giữ nguyên.

Luồng hiện tại: chọn chạy/đi bộ/đạp xe → cấp vị trí chính xác → đếm ngược → ghi GPS nền → Pause/Resume → xác nhận lưu/bỏ → xem tuyến, chỉ số, split và lịch sử từ SQLite. Khi mở lại sau khi tiến trình mất, đề nghị tiếp tục hoặc kết thúc, không cộng khoảng gián đoạn.

## Build và test

Yêu cầu: Linux, JDK 17, Android SDK 36, NDK r27c (`27.2.12479018`), Rust 1.88.0; Gradle 8.13 dùng wrapper. NDK và Rust cần target ARM64/x86_64. `scripts/env.sh` nhận công cụ trong `.tools/` nếu có, hoặc công cụ/environment hệ thống.

```bash
source scripts/env.sh
rustup target add aarch64-linux-android x86_64-linux-android
cargo test --manifest-path core/Cargo.toml --workspace --locked
cargo fmt --manifest-path core/Cargo.toml --all --check
cargo clippy --manifest-path core/Cargo.toml --workspace --all-targets --locked -- -D warnings
cargo run --manifest-path core/Cargo.toml --example replay -- tests/fixtures/running.json
android/gradlew -p android :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
android/gradlew -p android :app:assembleRelease :app:assembleDebugAndroidTest
```

Gradle tự gọi `scripts/build-native.sh release`: build Rust host, sinh Kotlin, build hai ABI Android rồi đóng gói. Mã sinh và `.so` không cần commit. JVM unit test gọi cùng Kotlin binding vào thư viện Rust host, kiểm tra ghi/mở lại SQLite. Bài instrumented nằm ở `src/androidTest`, chạy bằng `:app:connectedDebugAndroidTest` khi đã có thiết bị.

APK debug: `android/app/build/outputs/apk/debug/app-debug.apk`. Release hiện **chưa ký**. ID `local.kinetra.dev` chỉ dùng phát triển. Không có thanh toán thật hoặc dữ liệu mẫu trong APK release.

Nếu mạng yêu cầu proxy, truyền cấu hình JVM qua `JAVA_OPTS` cho wrapper và `-Dhttps.proxyHost/-Dhttps.proxyPort` cho Gradle. Dùng truststore CA của môi trường; không tắt xác thực TLS. Không commit proxy credentials hoặc đường dẫn riêng của máy.

## Cấu trúc

- `core/kinetra-core`: máy trạng thái, GPS, metrics, split, SQLite checkpoint và API UniFFI.
- `core/bindgen`: công cụ sinh binding Kotlin.
- `android/app/src/main`: Compose UI, foreground service location, notification, nguồn GPS Android.
- `tests/fixtures`: dữ liệu replay giả lập, ngoài Android release.
- `scripts`: môi trường và build native.
- `.github/workflows/ci.yml`: test Rust, build/lint Android và review dependency; chưa chạy trên GitHub.
- `docs`: trạng thái mốc, kiểm thử và danh mục phụ thuộc.

Chi tiết hoàn thành/chưa hoàn thành: [docs/IMPLEMENTATION_STATUS.md](../../docs/IMPLEMENTATION_STATUS.md). Giấy phép và tài nguyên: [THIRD_PARTY_NOTICES.md](../../THIRD_PARTY_NOTICES.md), [ASSET_REGISTRY.md](../../ASSET_REGISTRY.md). Chưa đủ điều kiện phát hành thương mại.

UI hiện dùng font/icon có giấy phép được trích từ prototype bằng `python3 scripts/import-ui-assets.py` (cần Node.js). Xem [ảnh đối chiếu Compose với thiết kế](../../docs/UI_ALIGNMENT.md). Chụp lại 14 ảnh kiểm tra bằng `android/gradlew -p android :app:testDebugUnitTest -PrecordUi=true --tests '*UiReviewTest'`. Bài chụp dùng dữ liệu riêng trong `src/debug`, không ghi vào lịch sử cá nhân và không có trong release.


Camera và Calendar ảnh: đã có mã M3 theo HTML, **chưa build/test cho thay đổi mới**. Xem [báo cáo M3](../../docs/M3_CAMERA_CALENDAR.md) để biết phạm vi, trial cục bộ và kiểm tra còn chờ. APK debug ngày 28/12 trước đó chưa chứa M3.

Story Editor, chia sẻ, widget và recap: đã nối mã M5b/M5c theo prototype, **chưa compile/test/build APK**. Phạm vi và kiểm tra còn chờ: [báo cáo chia sẻ/widget/recap](../../docs/SHARING_WIDGET_RECAP.md).

Trạng thái sau lần build chung: APK M3/M5 đã build debug thành công, signature/zipalign đạt; không chạy test/lint hoặc cài máy. Sửa popup quyền lần mở đầu được thêm sau đó và chưa build lại. Xem [báo cáo build cập nhật](../../docs/BUILD_REPORT.md).
