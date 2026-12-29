# Phát triển Kinetra

Tài liệu kỹ thuật dành cho người làm việc với source. Trang giới thiệu sản phẩm nằm ở [README](../README.md).

## Bắt đầu một lượt làm việc

Đọc [AGENTS.md](../AGENTS.md), [kế hoạch thực thi](../KINETRA_EXECUTION_PLAN.md), kiểm tra `git status` và nhận task theo ID. Đối chiếu UI với [mẫu gốc](../Kinetra_UI.html), hành vi sản phẩm với [đặc tả](../Kinetra_Plan.md). Giữ thay đổi của user và tài nguyên gốc.

Trong đợt review hiện tại, chỉ sửa source và ghi bằng chứng. **Không build APK/AAB, chạy Gradle assemble/package hoặc kích hoạt CI build cho từng fix.** Build chung khi user yêu cầu; commit/push/deploy theo quyền đã được cấp cho hành động tương ứng.

Trạng thái chi tiết không đặt trong README sản phẩm:

- [Kế hoạch và cổng nghiệm thu](../KINETRA_EXECUTION_PLAN.md): backlog duy nhất.
- [Báo cáo build](BUILD_REPORT.md): artifact/build nào đã thực sự được tạo.
- [Ghi chú source chưa phát hành](PENDING_CHANGES.md), [trạng thái triển khai](IMPLEMENTATION_STATUS.md).
- [Rust analytics](RUST_ANALYTICS.md), [review commerce](COMMERCE_REVIEW.md) và [cấu hình dịch vụ](COMMERCE_SETUP.md).

Source mới không đồng nghĩa APK đã được cập nhật. Host tests, Kotlin parsing, emulator backend và kiểm thử điện thoại là các loại bằng chứng riêng.

## Môi trường

Các phiên bản được pin trong source; đối chiếu các file cấu hình khi cập nhật:

| Thành phần | Cấu hình |
|---|---|
| Rust | 1.88.0, rustfmt/clippy và Android targets trong `rust-toolchain.toml` |
| Android | SDK 36, NDK r27c `27.2.12479018`, JDK 17 |
| Gradle | Wrapper 8.13; distribution checksum trong wrapper properties |
| ABI Android | `arm64-v8a`, `x86_64` |
| Backend | Node.js 22 theo `backend/functions/package.json` |

Chạy lệnh từ root repository, trừ khi đoạn lệnh chỉ rõ thư mục khác. `scripts/env.sh` nhận toolchain nằm trong `.tools/` nếu có; thư mục này được Git bỏ qua. Có thể dùng công cụ hệ thống với `ANDROID_HOME`/`ANDROID_NDK_HOME` phù hợp. Không commit đường dẫn SDK riêng, proxy credentials hoặc signing key.

## Cấu trúc source

| Thư mục | Trách nhiệm |
|---|---|
| `core/kinetra-core` | State machine, GPS/metrics, SQLite, journal, analytics/Calendar, quyền và dữ liệu chia sẻ |
| `core/bindgen` | UniFFI binding generator; Android hiện dùng Kotlin bindings |
| `android/app/src/main` | Compose, lifecycle/quyền, foreground GPS, CameraX, MapLibre, TTS, SDK identity/billing và adapters |
| `android/app/src/debug` | UI preview fixtures và cấu hình riêng bản debug |
| `backend/functions` | Xác minh giao dịch, trial, quyền, Family, deletion và test backend |
| `tests/fixtures` | Dữ liệu replay kiểm thử; không dùng làm nhật ký người dùng trong release |
| `scripts` | Môi trường, native build và source dependency inventory |
| `docs` | Review, kiểm thử, cấu hình, license và bản nháp pháp lý |

Core dùng chung chưa tự tạo đồng bộ. Workout sync, Swift/iOS và wearable được theo dõi riêng trong kế hoạch thực thi.

## Kiểm tra cục bộ không tạo APK

```bash
source scripts/env.sh
cargo test --manifest-path core/Cargo.toml -p kinetra-core --locked --offline
cargo fmt --manifest-path core/Cargo.toml --all --check
```

`--offline` cần dependency đã được tải vào cache. Khi chuẩn bị môi trường mới, bỏ cờ đó để Cargo tải dependency theo lockfile.

Kiểm tra thêm khi phù hợp với task:

```bash
cargo clippy --manifest-path core/Cargo.toml --workspace --all-targets --locked -- -D warnings
cargo run --manifest-path core/Cargo.toml --example replay --locked -- tests/fixtures/running.json
python3 scripts/dependency-inventory.py
```

Backend:

```bash
cd backend/functions
npm ci --ignore-scripts
npm test
npm run check
```

Có thể chạy cùng suite với `FIRESTORE_EMULATOR_HOST` trỏ đến emulator localhost. Rules check được skip nếu không có emulator; Auth Admin/Google Play dùng test double trong suite hiện tại. Xem [báo cáo phạm vi kiểm thử](COMMERCE_REVIEW.md). Không trỏ suite này vào project production.

## Build Android — chỉ khi user yêu cầu

```bash
source scripts/env.sh
android/gradlew -p android :app:assembleDebug --offline
```

Bỏ `--offline` ở lần chuẩn bị dependency mới nếu cần. APK chuẩn:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

Gradle `preBuild` gọi `scripts/build-native.sh release`: build Rust host, sinh Kotlin bindings, build Android ARM64/x86_64 rồi đưa native libraries vào app. Mã sinh và `.so` được bỏ qua trong Git. Thay đổi Rust API cần sinh lại binding/native từ cùng source, không ghép thư viện cũ với Kotlin mới.

Khi được phép chạy đợt xác minh Android, chọn các task phù hợp:

```bash
android/gradlew -p android :app:testDebugUnitTest :app:lintDebug
android/gradlew -p android :app:connectedDebugAndroidTest
```

Instrumented tests cần emulator/thiết bị. JVM tests gọi Rust qua UniFFI có thể cần thư viện host mới, không được dùng test kết quả của native library cũ làm bằng chứng cho source mới.

Release signing, AAB, cài lên máy và publish là hành động riêng. Package `local.kinetra.dev` hiện dành cho phát triển; không tự đổi ID/key/SKU hoặc dùng debug artifact làm bản thương mại.

## UI và tài nguyên

[Đối chiếu UI](UI_ALIGNMENT.md) lưu ảnh preview; ảnh dùng fixtures riêng, không phải dữ liệu cá nhân hay bằng chứng bản release mới nhất. Khi được yêu cầu chạy đợt chụp kiểm tra, dùng:

```bash
android/gradlew -p android :app:testDebugUnitTest -PrecordUi=true --tests '*UiReviewTest'
```

Asset importer gốc là `python3 scripts/import-ui-assets.py` và cần Node.js. Không chạy lại chỉ để làm mới README; giữ font, logo và icon user đã cung cấp. Tham khảo [asset registry](../ASSET_REGISTRY.md), [notices](../THIRD_PARTY_NOTICES.md) và [source inventory](DEPENDENCY_INVENTORY.json). Source inventory chưa phải Android/native SBOM đã resolve hoặc kết luận quyền phân phối.

## Cấu hình và vận hành

Google/Facebook/Firebase/Play cần cấu hình thật theo [COMMERCE_SETUP.md](COMMERCE_SETUP.md), đọc cùng [COMMERCE_REVIEW.md](COMMERCE_REVIEW.md) vì phần triển khai đã được mở rộng. Không đưa service-account private key hoặc Meta App Secret vào APK/repository. Giao dịch thật, bật billing và deploy cần quyền user; hiện đang để sau.

Nếu môi trường cần proxy, dùng cấu hình JVM/Gradle và truststore CA phù hợp; giữ xác thực TLS và không ghi credentials vào Git. Workflow [.github/workflows/ci.yml](../.github/workflows/ci.yml) hiện chạy bằng `workflow_dispatch`, không tự build khi push. Kích hoạt workflow đó có thể tạo APK nên cũng phải có yêu cầu build.

## Bản lưu tài liệu

[README kỹ thuật trước khi biên tập](archive/README_DEVELOPMENT_2026-12-29.md) được giữ làm lịch sử. Các số test, mô tả mốc và lệnh trong bản lưu có thể đã cũ; dùng kế hoạch thực thi cùng báo cáo có source/build tương ứng để xác định tình trạng hiện tại.
