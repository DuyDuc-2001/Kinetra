# Đối chiếu UI native với bản mẫu

**Các ảnh trong tài liệu này thuộc bản UI đã build trước đó.** Mã bản đồ nền, Pause và lọc tuyến đứng yên mới hơn chưa build/chụp lại. Xem [PENDING_CHANGES.md](PENDING_CHANGES.md).

Đợt sửa UI ngày 28/12/2026 sau phản hồi giao diện chưa giống HTML. Bản trước dùng layout MVP tự dựng; các test kỹ thuật đạt chưa chứng minh độ giống thiết kế.

## Đã sửa

| Thành phần mẫu HTML | Compose hiện tại |
|---|---|
| Font Be 400–800; h1 24, h2 17, h3 14; số lớn 43/41/60 | Font Be Vietnam Pro gốc, typography tương ứng; giữ vector wordmark riêng |
| Lucide 20/22 px, stroke 1.9 | VectorDrawable từ chính bundle v0.468.0 trong HTML; đã sửa chuyển polygon/polyline |
| `--bg`, `--card`, `--ink`, `--mut`, `--line`, `--soft`, `--blue` ở hai theme | Palette sáng/tối cùng giá trị; nền, stroke card và chữ phụ được đặt rõ, không dùng màu mặc định Material |
| Nội dung padding 16; card bo 21; hero bo 22 | Component dùng chung cho Home, Record, lịch sử, tổng kết, Insights và Profile |
| Home: avatar/chào, theme/bell, hero xanh, mục tiêu, 7 ngày, hoạt động gần đây | Đã dựng đúng thứ tự và bố cục; dữ liệu app chính từ SQLite; mục tiêu do người dùng đặt |
| Navigation 5 mục, nút Play nổi ở giữa | Thanh tab riêng, Lucide, nút tròn xanh viền surface và bóng; có selected semantics |
| Live: bản đồ toàn màn hình; top controls; panel bo 29; hai số chính; ba chỉ số phụ; hàng camera/Pause/Lock | Đã dựng; ẩn bottom nav khi Live. Camera chưa khả dụng và được vô hiệu hóa. Mất GPS/Pause từ snapshot thật |
| Record: sport segmented control, map 360, audio row, Start | Đã dựng; đếm ngược hủy khi rời Record; các thao tác đang thiếu mở thông tin thay vì giả lập tính năng |
| Tổng kết: hàng back/title/share, map + 3 stats, card chỉ số, split bar | Đã dựng từ dữ liệu đã lưu; không thêm steps/độ cao giả |
| Insights: 7 cột gradient và hàng kỷ lục/lịch sử | Biểu đồ từ dữ liệu thật; kỷ lục chưa triển khai |
| Profile: account card, các nhóm hàng, theme và pháp lý | Đã dựng; ảnh đại diện chọn từ picker và bản đồ ngoại tuyến đã nối chức năng thật trong source mới; notice font/icon đọc được từ app |

Giữ vùng chạm native đủ lớn cho thao tác chính nên một số hàng có chiều cao lớn hơn CSS. Các chỉ số tự giảm cỡ vừa ô khi cần để đồng hồ không bị cắt ở 360 dp. Không dựng status bar hoặc thanh gesture giả của điện thoại trong app.

## Ảnh Compose đã kiểm tra

Các ảnh dưới đây được render từ **component native đang dùng trong app**, bằng Robolectric native graphics + Roborazzi. Fixture tên/số liệu/tuyến chỉ nằm ở `src/debug/UiPreviewActivity`; không đại diện dữ liệu cá nhân và không có trong release. Ảnh là content root, không chứa status bar của OS.

| Màn | Sáng | Tối |
|---|---|---|
| Home · 360 dp | [Xem ảnh](ui-review/home-light-360.png) | [Xem ảnh](ui-review/home-dark-360.png) |
| Home · 412 dp | [Xem ảnh](ui-review/home-light-412.png) | [Xem ảnh](ui-review/home-dark-412.png) |
| Live · 360 dp | [Xem ảnh](ui-review/live-light-360.png) | [Xem ảnh](ui-review/live-dark-360.png) |
| Live · 412 dp | [Xem ảnh](ui-review/live-light-412.png) | [Xem ảnh](ui-review/live-dark-412.png) |
| Record · 360 dp | [Xem ảnh](ui-review/record-light-360.png) | [Xem ảnh](ui-review/record-dark-360.png) |

Các màn khác: [Tổng kết](ui-review/summary-light-360.png), [Thống kê](ui-review/insights-light-360.png), [Cá nhân](ui-review/profile-light-360.png), [Lịch](ui-review/calendar-light-360.png).

Đã nhìn trực tiếp Home sáng/tối, Live 360 dp, Record tối và tổng kết; các ảnh còn lại được lưu cùng để đối chiếu. Đây là bước kiểm tra hình ảnh, không phải kiểm chứng pixel-perfect tự động với HTML.

## Những chỗ còn khác và nguyên nhân

- **Bản đồ đường phố:** chưa tích hợp MapLibre ở M4. Hiện vẽ tuyến thật trên nền trung tính; không đưa SVG đường phố giả của prototype vào release.
- **Ảnh nền hero/avatar/media:** không mặc định chuyển ảnh mẫu chưa rõ quyền sang app. Hero giữ bố cục/gradient và dùng vector trang trí; avatar dùng mặc định tới khi có ảnh người dùng.
- **Lịch ảnh, camera và chia sẻ:** chưa hoàn thành M3/M5. Lưới ngày hiện không lộ hoạt động/media riêng tư; camera bị vô hiệu hóa, share chưa xuất tệp. Không lấy dữ liệu mẫu để làm các tính năng trông như đã hoạt động.
- **Dữ liệu:** tên “Duy Đức”, mục tiêu 35 km và kết quả 24,54 km chỉ là fixture đối chiếu. App chính hiện tên mặc định “Bạn”, tổng thật và mục tiêu tự đặt, không cố định số của HTML.
- **Thiết bị thật và font scale lớn:** chưa có bằng chứng chạy trên điện thoại. Đã thử emulator phần mềm nhưng không boot được trong thời gian kiểm tra; sau đó dừng tiến trình. Chưa nghiệm thu TalkBack hoặc font scale lớn.

## Tái tạo và kiểm tra

```bash
source scripts/env.sh
python3 scripts/import-ui-assets.py
android/gradlew -p android :app:testDebugUnitTest -PrecordUi=true --tests '*UiReviewTest'
android/gradlew -p android :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease :app:lintDebug :app:assembleDebugAndroidTest
```

Kết quả: 3 bài visual review đạt, sinh 14 ảnh; 2 test Kotlin–Rust tiếp tục đạt; build debug/release, instrumented APK và lint thành công. Test ảnh là opt-in; unit test thường không khởi động môi trường render. Không thêm dependency screenshot vào runtime release.

Hướng dẫn công cụ render đã tham khảo: [Roborazzi](https://github.com/takahirom/roborazzi). Giấy phép UI: [notice nguyên văn](../licenses/PROTOTYPE_UI_LICENSES.txt).
