## Hoàn thiện trial/account/Family/billing cục bộ — 29/12/2026 (chưa build Android/deploy)

Đã thêm trial theo danh tính ở server + authoritative trial trong Rust; link Google/Facebook, namespace dữ liệu theo account, chuyển nhật ký khách khi user chọn, sign-out/switch bằng process restart có kiểm soát; xóa account có reauth/fence/retry/local cleanup; giải thể Family; thay gói và trạng thái thanh toán. 55 Rust host test pass; 36 backend test-double và 37 Firestore-emulator test pass. Android mới kiểm tra tĩnh, 5 routing test mới chưa chạy; thực tế SDK/thiết bị/Play sandbox cần đợt tích hợp sau cấu hình. Đã có source dependency inventory và bản nháp pháp lý. Chi tiết mới nhất: [COMMERCE_REVIEW.md](COMMERCE_REVIEW.md). Các đoạn phía dưới ghi lịch sử các đợt trước, không thay thế trạng thái mới này.

## Rust analytics và Calendar — 29/12/2026 (chưa build Android)

Đã chuyển tổng hợp Home/Thống kê/widget và nhóm/lọc/tổng Calendar/ảnh bìa về Rust; Android dùng snapshot từ core trên dispatcher đọc riêng, không cộng lại toàn bộ lịch sử trong Compose. Dùng chung quy tắc timezone với Share/Recap và gộp truy vấn metadata media. 53 test Rust host pass (11 ca analytics mới); Kotlin mới kiểm tra cú pháp và đối chiếu API bindings sinh thử, chưa compile/test Android hoặc build APK. Chưa có benchmark Android nên chưa kết luận mức tăng tốc. Firebase/Meta/Play Console/deploy tiếp tục tạm hoãn. Chi tiết: [RUST_ANALYTICS.md](RUST_ANALYTICS.md).

## Commerce source implementation — 29/12/2026 (not built/deployed)

Google/Facebook sign-in SDK wiring, five Play products from the plan, membership/restore UI, Firebase Functions purchase verification/acknowledgement/RTDN/reconciliation, transactional four-person Family, and bounded verified-access bridge into Rust. No phone/SMS. 17 backend policy tests pass on Node 24; JS module import/syntax and Kotlin/XML/Rust static checks performed. Android/Rust integration not compiled; no real provider/payment/Firestore concurrency test. Deployment targets Node 22 and needs validation there. Project credentials, final Play package, product setup and actual deployment are still required. Local diary is pinned to its first signed-in account; multi-account migration/cloud sync and authoritative server trial are not implemented. See [COMMERCE_SETUP.md](COMMERCE_SETUP.md).

# Trạng thái triển khai — cập nhật offline 29/12/2026

**Plan controls mới đã triển khai sau APK:** Start chỉ ở nút lớn; nav giữa dùng activity/chỉ điều hướng; audio có switch trực tiếp ở Record/Cá nhân và gear/Thử giọng. **Chưa compile/build/test**; [START_AND_AUDIO_CONTROLS.md](START_AND_AUDIO_CONTROLS.md).

**Sau APK 11:01:** bỏ dòng phụ hồ sơ; sửa nháy khi đổi ngôn ngữ bằng cập nhật UI tại chỗ và giữ Activity. Nguồn mới **chưa compile/build/test**; [LANGUAGE_FLICKER_FIX.md](LANGUAGE_FLICKER_FIX.md).

**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

**Hồ sơ/icon sau APK:** sửa tên và ảnh trong Edit profile, bỏ chữ Nhịp tập luyện; ba icon môn lấy nguyên PNG người dùng, dùng chung UI. **Chưa compile/build/test**; [PROFILE_AND_SPORT_ICONS.md](PROFILE_AND_SPORT_ICONS.md).

**GPS trước Start sau APK:** popup mở Settings khi vị trí tắt; Record có bản đồ/GPS preview chỉ trong foreground, không tạo buổi và có handoff sang tracking. **Chưa compile/build/test**; [PRESTART_GPS.md](PRESTART_GPS.md).

**Nút giữa sau APK:** ripple tròn; từ màn khác mở setup, đúng setup mới Start qua quyền/đếm ngược, có phiên chỉ mở lại. **Chưa compile/build/test**; [RECORD_BUTTON_FIX.md](RECORD_BUTTON_FIX.md).

**Sửa bản đồ sau APK:** credit ⓘ dưới phải, sport marker ở GPS cuối, snapshot light/dark riêng và fallback cho buổi cũ. Nguồn mới **chưa compile/build/test**; [MAP_PRESENTATION_FIX.md](MAP_PRESENTATION_FIX.md).

**Sửa sau APK 29/12:** viewer Photo/Video vẫn cắt footer trên máy người dùng; đã thay khung dialog/insets và ghim hàng nút, giới hạn ảnh theo HTML. Mã sửa mới **chưa compile/build/test**; [MEDIA_VIEWER_FIX.md](MEDIA_VIEWER_FIX.md).

**Build chung 29/12/2026:** mã offline và Việt/Anh hiện đã compile/build debug, signature/zipalign đạt. Test/lint và nghiệm thu thiết bị vẫn chưa chạy; các ghi chú chưa build bên dưới là lịch sử trước lần này. [BUILD_REPORT.md](BUILD_REPORT.md).

**Ngôn ngữ 29/12/2026:** thêm chọn Theo hệ thống/Việt/Anh trong Cá nhân, resources hai ngôn ngữ, locale cho widget/thông báo/TTS; chưa compile/build/test. Xem [LANGUAGE_SUPPORT.md](LANGUAGE_SUPPORT.md).

**M4 mới:** đã nối sổ lượt theo tỉnh/thành, gợi ý ở buổi thứ hai, tải nền WorkManager có Wi-Fi/notification/retry, khôi phục sau chết tiến trình và quota chung. Đây là vùng nhỏ OpenFreeMap, chưa phải gói trọn tỉnh/CDN/checksum của mục 4.1. **Chưa compile/build/test**. Xem [OFFLINE_MAPS.md](OFFLINE_MAPS.md). Các đoạn dưới giữ kết quả lịch sử của những đợt trước.

**Trạng thái mã mới nhất:** đã nối nguồn M3 và M5b/M5c: Camera/Calendar ảnh, Story Editor ảnh/video, chia sẻ nhiều tệp, widget và recap tuần/tháng. Bám HTML gốc. **M3/M5 đã build debug thành công; chưa chạy test/lint hoặc thử trên máy. Sửa popup quyền lần mở đầu được làm sau build, chưa compile/build lại.** Xem [SHARING_WIDGET_RECAP.md](SHARING_WIDGET_RECAP.md), [M3_CAMERA_CALENDAR.md](M3_CAMERA_CALENDAR.md) và [PENDING_CHANGES.md](PENDING_CHANGES.md). [BUILD_REPORT.md](BUILD_REPORT.md) phân biệt lần build M3/M5 mới với kết quả 19 Rust + 6 JVM của APK cũ.

Theo `Kinetra_Plan.md` v1.3. Đã triển khai nền tảng M0 → M1 → M2 và một phần M2b/M4, đã bổ sung nguồn M3/M5b/M5c, chưa phải toàn bộ V1.

## Kết quả theo mốc

| Mốc | Đã triển khai | Giới hạn nghiệm thu |
|---|---|---|
| M0 | Cargo workspace; Android Kotlin/Compose; UniFFI sinh binding; build Rust host + ARM64/x86_64; Gradle wrapper có checksum; CI; fixture và replay; build APK debug/release | Test Kotlin → Rust chạy trên JVM host. APK bài thử Android đã build; chưa thực thi trên điện thoại/emulator |
| M1 | Một phiên hoạt động/người dùng; lệnh idempotent; pause thủ công/auto pause; GPS quality độc lập; lọc tọa độ/sai số/tốc độ bất thường; khoảng mất tín hiệu; pace/tốc độ/kcal ước tính; split từng km; nguồn GPS có device ID, boot ID và sequence; tách active time và chặn tuyến đứng yên | 19 test Rust đạt. Chưa có trace thực địa, hiệu chỉnh bộ lọc trên cua/hầm, bộ lọc độ cao hoặc lap thủ công |
| M2 | Foreground service location; đếm ngược; GPS Android; snapshot dùng chung UI/notification; SQLite WAL + checkpoint; recovery sau chết tiến trình/reboot; xác nhận lưu/bỏ; Home, Record, tổng kết, lịch sử, thống kê cơ bản; sáng/tối; logo gốc | Chưa nghiệm thu ghi liên tục khi tắt màn hình/mất mạng trên thiết bị, HyperOS, pin/PSS, font lớn và TalkBack |
| M2b | Notification thu gọn/mở rộng; Pause/Resume gắn session ID; chặn stale action; Finish mở Activity xác nhận; chế độ riêng tư; không đưa tọa độ/ảnh/tuyến lên màn hình khóa | Chưa thử khóa thật, từ chối/ẩn notification, thu hồi quyền khi đang ghi hoặc lệnh trùng từ OS |
| M3 | Nguồn CameraX chụp/quay, camera trước/sau, zoom/flash theo thiết bị; metadata core schema v4; Calendar ảnh theo HTML; album, cover, ghi chú, marker media trên ảnh tuyến; trial cục bộ | Đã biên dịch debug; chưa test/thiết bị. 8 test Rust và 4 test JVM mới đã viết nhưng chưa chạy. Quyền trả phí/backend còn ở mốc sau; Story đã có nguồn M5b chưa build |
| M4 | MapLibre/OpenFreeMap online, sáng/tối, overlay tuyến, marker, kéo/zoom, về tuyến, attribution/fallback; đã thêm nguồn chọn và tải vùng offline sáng+tối, tiến độ, tạm dừng/tiếp tục/xóa | Phần offline mới chưa compile/thử trên thiết bị; chưa có popup buổi thứ hai, giới hạn tổng dung lượng hoặc nghiệm thu renderer/mạng |
| M5 | Có thống kê cơ bản, mục tiêu km tuần lưu cục bộ và nguồn Audio Coach mỗi kilomet cho cả ba môn | Audio Coach mới chưa compile/test; trial cục bộ phục vụ M3 chưa build; chưa có entitlement server/Paid, đăng nhập, giao dịch hoặc Family. Giáo án tập luyện và phân tích nâng cao đã được bỏ khỏi phạm vi V1 |
| M5b/M5c | Nguồn Story ảnh/video, layout dùng chung preview/export, chia sẻ qua FileProvider, worker nền có tiến độ/hủy, widget 7 ngày, recap nhiều trang/hai nguồn nền | Đã build debug; chưa test/thiết bị. Thêm 8 test Rust và 8 test JVM chưa chạy. Cần kiểm tra codec/âm thanh/hướng, Sharesheet/SAF, launcher widget, TTL và hiệu năng |
| M6 | Có APK debug và các báo cáo phát triển | Chưa nghiệm thu hiệu năng/pin/GPS thực địa, pháp lý/store, ký release hoặc phát hành |

M0–M2 có mã chạy và APK build được, nhưng các mốc có điều kiện nghiệm thu thiết bị chưa được đánh dấu hoàn tất.

## Tài nguyên và giao diện

- Giữ nguyên các tài liệu/HTML gốc và hai SVG được cung cấp. Đã mở prototype bằng Firefox headless để đối chiếu hình ảnh.
- Chuyển đường vector và ellipse của logo sang VectorDrawable, giữ tỷ lệ. Wordmark navy đặt trên nền trắng trong cả hai theme; icon/notification dùng biểu tượng trắng.
- Compose native, không WebView. UI đã được sửa theo prototype: font Be Vietnam Pro gốc, Lucide, các token màu/khoảng cách/bo góc, Home có hero xanh + nhịp tập luyện + thẻ tuyến, thanh tab với nút Ghi nổi, Live Tracking toàn màn hình và panel nổi. Đi bộ không hiện tốc độ tức thời; tổng kết không hiện tốc độ tức thời.
- Bản đồ đường phố dùng MapLibre/OpenFreeMap, có overlay GPS thật và attribution; khi tải lỗi giữ chế độ xem tuyến. GPS hoạt động độc lập với mạng/bản đồ. Nguồn mới cho phép tải vùng app-private để MapLibre dùng khi mất mạng nhưng chưa build/nghiệm thu; không dùng SVG bản đồ mô phỏng của HTML.
- Font và icon từ HTML được nhập kèm nguyên văn giấy phép OFL/ISC; xem `ASSET_REGISTRY.md`. Không đưa ảnh/video hoặc số liệu/tuyến giả từ HTML vào release. Fixture chỉ nằm trong `tests/fixtures` và `src/debug`; test Android nằm ngoài source set release.
- Camera và Calendar media đã có nguồn M3 theo HTML, chưa build. Free thấy lưới ngày công khai và giới thiệu; Trial mở lịch/album có gate core. Story/Recap/widget đã có nguồn M5b/M5c chưa build; Premium/Paid còn chưa có. Không hiển thị dữ liệu giả trong app chính.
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

Schema SQLite v5 mở rộng v3/v4: `activities` chứa checkpoint JSON và trạng thái/lịch sử, `commands` lưu khóa chống lệnh trùng, `gps_points` chứa polyline và mẫu GPS hợp lệ gốc. Có counter active time riêng; checkpoint cũ không biết counter này giữ null. Mỗi giao dịch ghi checkpoint cùng điểm tuyến. Index giới hạn một phiên active trên mỗi user ID. Đã thêm bảng media, journal_notes, journal_access và journal_grants cho M3, story_layouts/recap_positions cho M5b/M5c; analytics/maps/entitlements server của V1 còn thiếu.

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

Repo Git đã được nối về thư mục gốc sau lần push đầu từ checkout riêng. Nhánh `main`, remote `DuyDuc-2001/Kinetra`; lần push đã xác nhận commit `25a767f`. Các sửa test/tài liệu của lần build sau đó hiện còn ở working tree, chưa push tiếp.

## Việc tiếp theo theo thứ tự plan

1. Chạy `:app:connectedDebugAndroidTest` và kiểm thử Start/Pause/Resume/Finish, recovery, GPS lost, tắt màn hình, mất mạng trên thiết bị; bổ sung trace cho cả ba môn.
2. Nghiệm thu M2/M2b: notification khóa thật, stale action, từ chối/thu hồi quyền, thiếu dung lượng, HyperOS, font lớn/TalkBack. Hiệu chỉnh GPS, moving time, split và calories dựa trên trace.
3. M3 đã có nguồn CameraX/video/Calendar; tiếp theo sinh binding khi được build, chạy ca hồi quy, nghiệm thu thiết bị và đối chiếu hình native với HTML.
4. Hoàn thiện phần offline của M4 → M5 → M5b → M5c: bản đồ vùng, entitlement đã xác thực/thanh toán sandbox; nghiệm thu nguồn chia sẻ/widget/Recap mới theo mục 3.5/3.7/3.8.
5. Trước phát hành: giải quyết review MPL của UniFFI và asset/nhãn hiệu, notice/SBOM đầy đủ, dependency audit, benchmark thiết bị và checklist store.

Chưa chốt ID production, chưa có giao dịch, ký phát hành, upload hoặc publish. CI đã cấu hình nhưng chưa chạy trên GitHub; dependency license gate cố ý chưa chấp nhận MPL-2.0 khi review còn mở.

Tài liệu nền tảng đã kiểm tra khi dựng service/FFI: [Android foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [UniFFI Kotlin/Gradle](https://mozilla.github.io/uniffi-rs/latest/kotlin/gradle.html). Kết quả kiểm tra và lệnh thực tế: [VERIFICATION.md](VERIFICATION.md).
