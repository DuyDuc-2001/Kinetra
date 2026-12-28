# Trạng thái triển khai — 28/12/2026

**Cập nhật đang chờ build:** đã bổ sung mã MapLibre/OpenFreeMap và sửa Pause/GPS đứng yên, nhưng chưa biên dịch/chạy test theo yêu cầu người dùng. Đọc [PENDING_CHANGES.md](PENDING_CHANGES.md) trước các kết quả build cũ bên dưới. Push mã không tự chạy CI.

Theo `Kinetra_Plan.md` v1.3. Đây là đợt triển khai nền tảng M0 → M1 → M2, chưa phải toàn bộ V1.

## Kết quả theo mốc

| Mốc | Đã triển khai | Giới hạn nghiệm thu |
|---|---|---|
| M0 | Cargo workspace; Android Kotlin/Compose; UniFFI sinh binding; build Rust host + ARM64/x86_64; Gradle wrapper có checksum; CI; fixture và replay; build APK debug/release | Test Kotlin → Rust chạy trên JVM host. APK bài thử Android đã build; chưa thực thi trên điện thoại/emulator |
| M1 | Một phiên hoạt động/người dùng; lệnh idempotent; pause thủ công/auto pause; GPS quality độc lập; lọc tọa độ/sai số/tốc độ bất thường; khoảng mất tín hiệu; pace/tốc độ/kcal ước tính; split từng km; nguồn GPS có device ID, boot ID và sequence | 14 test host đạt. Chưa có trace thực địa, hiệu chỉnh bộ lọc trên cua/hầm, bộ lọc độ cao hoặc lap thủ công |
| M2 | Foreground service location; đếm ngược; GPS Android; snapshot dùng chung UI/notification; SQLite WAL + checkpoint; recovery sau chết tiến trình/reboot; xác nhận lưu/bỏ; Home, Record, tổng kết, lịch sử, thống kê cơ bản; sáng/tối; logo gốc | Chưa nghiệm thu ghi liên tục khi tắt màn hình/mất mạng trên thiết bị, HyperOS, pin/PSS, font lớn và TalkBack |
| M2b | Notification thu gọn/mở rộng; Pause/Resume gắn session ID; chặn stale action; Finish mở Activity xác nhận; chế độ riêng tư; không đưa tọa độ/ảnh/tuyến lên màn hình khóa | Chưa thử khóa thật, từ chối/ẩn notification, thu hồi quyền khi đang ghi hoặc lệnh trùng từ OS |

M0–M2 có mã chạy và APK build được, nhưng các mốc có điều kiện nghiệm thu thiết bị chưa được đánh dấu hoàn tất.

## Tài nguyên và giao diện

- Giữ nguyên các tài liệu/HTML gốc và hai SVG được cung cấp. Đã mở prototype bằng Firefox headless để đối chiếu hình ảnh.
- Chuyển đường vector và ellipse của logo sang VectorDrawable, giữ tỷ lệ. Wordmark navy đặt trên nền trắng trong cả hai theme; icon/notification dùng biểu tượng trắng.
- Compose native, không WebView. UI đã được sửa theo prototype: font Be Vietnam Pro gốc, Lucide, các token màu/khoảng cách/bo góc, Home có hero xanh + nhịp tập luyện + thẻ tuyến, thanh tab với nút Ghi nổi, Live Tracking toàn màn hình và panel nổi. Đi bộ không hiện tốc độ tức thời; tổng kết không hiện tốc độ tức thời.
- Bản đồ hiện là nền đơn giản với polyline GPS thật, chưa có nền đường phố. GPS hoạt động độc lập với mạng/bản đồ; không dùng SVG bản đồ mô phỏng của HTML.
- Font và icon từ HTML được nhập kèm nguyên văn giấy phép OFL/ISC; xem `ASSET_REGISTRY.md`. Không đưa ảnh/video hoặc số liệu/tuyến giả từ HTML vào release. Fixture chỉ nằm trong `tests/fixtures` và `src/debug`; test Android nằm ngoài source set release.
- Calendar media/camera/Premium/Story/Recap/widget chưa triển khai; tab Lịch có lưới ngày công khai và giới thiệu tính năng, chưa mở nhật ký/ảnh riêng tư. Màn app chính không hiển thị dữ liệu giả.
- Đã render 14 ảnh Compose bằng Robolectric/Roborazzi tại 360/412 dp, sáng/tối và đối chiếu trực quan các màn chính. Đã sửa icon polygon/polyline bị mất, số thời gian bị cắt và màu nút trên bản đồ khi dùng theme tối. Ảnh đối chiếu và các chỗ còn khác mẫu: [UI_ALIGNMENT.md](UI_ALIGNMENT.md).

## File đã thêm/thay đổi

| Nhóm mốc | File chính |
|---|---|
| M0 | `core/Cargo.toml`, `core/Cargo.lock`, `core/bindgen/`, `core/kinetra-core/uniffi.toml`, `rust-toolchain.toml`, `.cargo/config.toml`, `scripts/`, `android/settings.gradle.kts`, `android/build.gradle.kts`, `android/app/build.gradle.kts`, `android/gradlew*`, `android/gradle/wrapper/`, `.github/workflows/ci.yml` |
| M1 | `core/kinetra-core/src/models.rs`, `engine.rs`, `lib.rs`, `tests/session.rs`, `examples/replay.rs`, `examples/gps_benchmark.rs`, `tests/fixtures/running.json` |
| M2/M2b | `android/app/src/main/AndroidManifest.xml`, `KinetraApp.kt`, `TrackingService.kt`, `MainActivity.kt`, `Format.kt`, `res/drawable/`, `res/values/`, `res/xml/`, các bài thử `src/test/` và `src/androidTest/` |
| Tài liệu | `README.md`, `ASSET_REGISTRY.md`, `THIRD_PARTY_NOTICES.md`, `core/deny.toml`, `benchmarks/README.md`, `docs/` |

Các đường dẫn Kotlin trong bảng nằm dưới `android/app/src/main/java/local/kinetra/app/`.

## Lưu trữ và khôi phục

Schema SQLite v2 là bước đầu: `activities` chứa checkpoint JSON và trạng thái/lịch sử, `commands` lưu khóa chống lệnh trùng, `gps_points` chứa polyline và mẫu GPS hợp lệ gốc. Mỗi giao dịch ghi checkpoint cùng điểm tuyến. Index giới hạn một phiên active trên mỗi user ID. Chưa tách đủ các bảng analytics/media/maps/entitlements của V1.

Migration thêm cột sample, giữ checkpoint và tuyến cũ; các điểm cũ không có mẫu gốc giữ NULL. Không tự suy diễn dữ liệu thiếu. Từ chối mở database có schema mới hơn để tránh hạ phiên bản. Recovery đưa phiên về Pause thủ công, tách đoạn và không cộng thời gian/quãng đường không quan sát được.

UI/notification đọc cùng snapshot Rust. Service không tạo GPS thứ hai cho notification; chỉ đọc các điểm tuyến mới qua cursor. Khi đang xem lịch sử, GPS của phiên mới không ghi đè tuyến đang xem. Không vẽ tuyến khi Activity ở nền.

Chưa có đăng nhập/đổi tài khoản; Android dùng chủ sở hữu cục bộ `local-owner`. Core đã có kiểm tra ownership, kiểm thử cách ly dữ liệu. Không tự upload, không thu thập chỉ số cơ thể. Backup/transfer hệ thống bị loại trừ cho dữ liệu hiện tại. Dữ liệu sẽ mất khi gỡ app nếu chưa có bản sao; tính năng xuất dữ liệu đầy đủ còn ở backlog.

## Công cụ thực tế

| Công cụ | Phiên bản |
|---|---|
| Rust | 1.88.0, rustfmt + clippy, ARM64/x86_64 Android targets |
| UniFFI | 0.29.4 |
| rusqlite | 0.32.1, SQLite bundled |
| Java | Temurin 17.0.21.1+2 |
| Gradle / AGP | 8.13 / 8.10.1 |
| Kotlin / Compose compiler | 2.2.0 |
| Compose BOM | 2024.12.01, dùng phiên bản có sẵn trong cache |
| Android SDK | compile/target 36, min 26 |
| NDK | r27c, 27.2.12479018 |
| JNA | 5.17.0 AAR Android; JAR riêng cho runtime test JVM |

Rust, JDK 17 và NDK được cài cô lập trong `.tools/`, nằm trong gitignore. Java mặc định ban đầu là 8 nên các lệnh dùng `source scripts/env.sh`. Proxy và CA của môi trường được truyền khi chạy, không nhúng credential vào mã.

`git status` ban đầu trả `not a git repository`: thư mục `.git` hiện là mount chỉ đọc, không có metadata repo dùng được. Không init, commit hoặc sửa vùng này.

## Việc tiếp theo theo thứ tự plan

1. Chạy `:app:connectedDebugAndroidTest` và kiểm thử Start/Pause/Resume/Finish, recovery, GPS lost, tắt màn hình, mất mạng trên thiết bị; bổ sung trace cho cả ba môn.
2. Nghiệm thu M2/M2b: notification khóa thật, stale action, từ chối/thu hồi quyền, thiếu dung lượng, HyperOS, font lớn/TalkBack. Hiệu chỉnh GPS, moving time, split và calories dựa trên trace.
3. M3: CameraX/video, Calendar theo múi giờ bắt đầu, thư viện media chỉ từ phiên đang ghi; không nhập Gallery vào phiên.
4. M4 → M5 → M5b → M5c: bản đồ, quyền/trial/thanh toán sandbox, chia sẻ/widget và Recap đúng mục 3.8.
5. Trước phát hành: giải quyết review MPL của UniFFI và asset/nhãn hiệu, notice/SBOM đầy đủ, dependency audit, benchmark thiết bị và checklist store.

Chưa chốt ID production, chưa có giao dịch, ký phát hành, upload hoặc publish. CI đã cấu hình nhưng chưa chạy trên GitHub; dependency license gate cố ý chưa chấp nhận MPL-2.0 khi review còn mở.

Tài liệu nền tảng đã kiểm tra khi dựng service/FFI: [Android foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [UniFFI Kotlin/Gradle](https://mozilla.github.io/uniffi-rs/latest/kotlin/gradle.html). Kết quả kiểm tra và lệnh thực tế: [VERIFICATION.md](VERIFICATION.md).
