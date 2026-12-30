# Third-party notices — development inventory

Đây là danh mục phát triển ban đầu, chưa phải bộ notice đủ để phát hành thương mại. Release hiện chưa được phép xuất bản theo mục 10 của plan: còn review tài nguyên nhận diện, SBOM Android, notice và chính sách riêng tư.

| Thành phần trực tiếp | Phiên bản | Giấy phép tham chiếu |
|---|---|---|
| UniFFI | 0.29.4 | MPL-2.0 — cần review riêng theo plan |
| rusqlite | 0.32.1 | MIT |
| SQLite bundled | Qua libsqlite3-sys 0.30.1 | Public domain / blessing — xác nhận trong báo cáo phụ thuộc |
| serde / serde_json | Xem core/Cargo.lock | MIT OR Apache-2.0 |
| thiserror | Xem core/Cargo.lock | MIT OR Apache-2.0 |
| Kotlin | 2.2.0 | Apache-2.0 |
| AndroidX Compose / Activity / Core / Lifecycle | Xem android/app/build.gradle.kts | Apache-2.0 |
| AndroidX CameraX | 1.4.2 (camera2, lifecycle, view, video), chưa resolve/build | Apache-2.0; cần cập nhật dependency/notice khi build |
| AndroidX ExifInterface | 1.3.7 | Apache-2.0 |
| AndroidX Media3 | 1.5.1 (ExoPlayer, UI, Transformer, Effect), chưa resolve/build | Apache-2.0; dùng codec hệ thống, không thêm FFmpeg extension |
| AndroidX WorkManager | 2.10.0, chưa resolve/build | Apache-2.0; bổ sung notice/transitive inventory khi build |
| chrono / chrono-tz | 0.4.41 / 0.10.4, Cargo.lock đã cập nhật | Cần thu thập license/notice từ source trước phát hành; chưa build |
| kotlinx.coroutines | 1.8.1 | Apache-2.0 |
| Google Play services Location | 21.4.0, compile debug 30/12/2026 | Google SDK terms; thu thập POM/transitive notices và hoàn tất disclosure dịch vụ vị trí trước release |
| JNA | 5.17.0 | LGPL-2.1-or-later OR Apache-2.0 — cần xác nhận lựa chọn Apache và notice |
| Gradle wrapper | 8.13 | Apache-2.0 |
| MapLibre Native Android | 13.8.1, dependency mới chưa resolve/build | BSD-2-Clause theo POM; còn cần thu thập notice/dependency native đầy đủ |
| OpenFreeMap / OpenMapTiles / OSM | Style Positron/Dark online + vùng nhỏ offline qua MapLibre | Nguồn/liên kết qua control ⓘ chung của app (Live, ảnh tuyến, offline); offline theo Terms đọc 29/12/2026 (3.000 tile/50 MB mỗi lượt); xem docs/OFFLINE_MAPS.md |
| Be Vietnam Pro 400–800 | 1.002, byte font trong prototype | SIL OFL-1.1, copyright 2021 The Be Vietnam Pro Project Authors |
| Lucide | 0.468.0, 42 vector icon | ISC, copyright Lucide Contributors và phần Feather/Cole Bemis như notice gốc |
| Robolectric / Roborazzi | 4.14.1 / 1.39.0 | MIT / Apache-2.0, chỉ phụ thuộc kiểm thử JVM |

Giữ nguyên toàn bộ notice font/icon từ tài liệu người dùng trong [licenses/PROTOTYPE_UI_LICENSES.txt](licenses/PROTOTYPE_UI_LICENSES.txt). APK đóng gói bản tương tự tại `res/raw/ui_licenses.txt`, đọc được từ Cá nhân → Giấy phép giao diện. Font không bị sửa đổi; vector icon giữ hình học, áp dụng stroke UI theo CSS của prototype. Không sử dụng ảnh mẫu hoặc dữ liệu bản đồ giả của prototype trong release.

`core/deny.toml` cố ý chưa cho phép MPL-2.0 để kiểm tra license chặn ở bước review UniFFI. Không đổi deny rule thành pass nếu chưa có kết luận. Mã sinh UniFFI chứa khai báo MPL; cần thu thập source/notice và xác định nghĩa vụ đối với phần được phân phối.

Lệnh lập danh mục Rust: `cargo metadata --manifest-path core/Cargo.toml --locked --format-version 1`. Lệnh Android: `android/gradlew -p android :app:dependencies`. Các báo cáo đã chạy nằm trong `docs/`.

## Commerce integration — source added 29/12/2026, Android dependencies not resolved/built

| Component | Version | Review status |
|---|---|---|
| Firebase Android Auth / Functions / App Check | BoM 34.18.0; compile debug 30/12/2026 | Pin tương thích Kotlin 2.2; collect SDK/transitive notices and privacy disclosures before release |
| AndroidX Credentials | 1.3.0 | Apache-2.0; new source integration not compiled |
| Google ID library | 1.1.1 | Review POM/Google SDK terms and notices |
| Google Play Billing | 8.3.0 | Google SDK terms; verify version eligibility at submission |
| Meta Facebook Login | 18.1.3 | Facebook Platform License; review permissions, terms and data disclosures |
| Firebase Admin / Functions / googleapis (backend only) | Exact versions in backend/functions/package-lock.json | Dependencies installed with lifecycle scripts disabled; collect transitive license inventory before deployment |

No Meta App Secret or service-account private key is embedded in Android. Facebook automatic app-event logging and advertising-ID collection are disabled in this integration.
