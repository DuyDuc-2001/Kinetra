# Thống kê và Calendar chuyển về Rust — 29/12/2026

## Đã thay đổi

- `analytics.rs` là nơi tính tổng 7 ngày, số buổi, quãng đường, thời gian di chuyển/thời gian tập, calories, tổng từng môn và nhóm ngày Calendar.
- Home, Thống kê và widget dùng cùng `DashboardSummary`. Tổng theo môn giữ phạm vi toàn bộ lịch sử như trước; biểu đồ và tổng tuần là bảy ngày gồm hôm nay. Không đổi định nghĩa thời gian hiển thị: Home dùng moving time, widget dùng active time, dữ liệu legacy thiếu active time vẫn là chưa xác định.
- Dashboard đọc checkpoint đã lưu của đúng chủ dữ liệu trong một lượt và trả bản tổng hợp nhỏ qua UniFFI. Không truyền toàn bộ lịch sử từ Compose sang Rust mỗi lần vẽ lại.
- Calendar gọi một API `calendarMonth` cho cả tháng: lọc tháng/môn, nhóm ngày, tổng, thứ tự buổi, metadata ảnh/video và ảnh bìa đều do core quyết định. Không đọc byte ảnh/video hoặc GPS route trong truy vấn này.
- SQL Calendar lọc cửa sổ UTC theo index trước, rồi xác định ngày bằng timezone đã lưu của từng phiên; không dùng timezone hiện tại của điện thoại để gán lại ngày.
- Logic ngày theo timezone được dùng chung với Share/Recap, hỗ trợ IANA/DST, UTC/GMT và offset cố định. Zone hỏng không bị âm thầm đổi thành ngày của thiết bị.
- Truy vấn metadata media được dùng chung, lấy tất cả item của một phiên bằng một truy vấn có kiểm tra chủ dữ liệu; bỏ kiểu lấy ID rồi truy vấn lại từng item.
- Repository thực hiện các truy vấn mới trên WAL reader/dispatcher chia sẻ, ngoài dispatcher xử lý GPS. Android vẫn định dạng số/ngày, vẽ biểu đồ/lưới và nạp thumbnail.
- Dashboard cập nhật khi lịch sử thay đổi, quay lại foreground hoặc sang ngày mới (kiểm tra mỗi phút khi foreground). Lỗi đọc có thông báo và nút thử lại; widget dùng thông báo mở app thay vì tiếp tục hiển thị số cũ như thể mới tải thành công.

## Xác minh

Đã chạy:

```bash
source scripts/env.sh
cargo test --manifest-path core/Cargo.toml -p kinetra-core --locked --offline
```

53 test Rust pass, gồm 11 test analytics mới và các test engine/GPS/journal/sharing hiện có. Các test verified membership trước đây chưa chạy cũng đã chạy trong đợt này.

Analytics kiểm tra: ranh giới tuần, tổng từng môn, năm nhuận, đổi năm, fixed offset/DST, legacy active time, input không hợp lệ/overflow, Calendar theo môn/timezone, thứ tự ổn định, ảnh bìa/fallback, bỏ media chưa hoàn tất, hết quyền và cách ly chủ dữ liệu.

Đã sinh thử Kotlin bindings vào `/tmp/kinetra-analytics-bindings` để đối chiếu tên API/model. Không thay thư viện native đóng gói Android bằng thư viện host. Có kiểm tra cú pháp Kotlin, resource XML và diff.

**Chưa biên dịch Android, chạy test Kotlin/Compose, build APK hay kiểm thử trên điện thoại.** Test Rust host không xác minh code Kotlin, Android ABI, tốc độ UI hoặc pin. Lần build Android được người dùng yêu cầu tiếp theo sẽ sinh lại bindings và native libraries từ source mới.

## Giới hạn và việc tiếp theo

- Không có số đo trước/sau trên Android nên chưa tuyên bố app nhanh hơn bao nhiêu. Lợi ích đã xác định từ cấu trúc: bỏ phép lọc/cộng lịch sử trong Home/Thống kê/Calendar/widget và giảm số lượt FFI của Calendar từ từng buổi xuống một lần mỗi truy vấn tháng.
- Dashboard vẫn phải đọc checkpoint toàn bộ lịch sử để giữ hàng thống kê theo môn là all-time. Chưa có bảng tổng hợp incremental/materialized; cần benchmark trước khi thêm cache/migration.
- Truy vấn metadata Calendar vẫn có truy vấn theo từng buổi bên trong Rust, không phải một SQL duy nhất cho toàn bộ tháng. Byte ảnh và video vẫn được Android tải khi cần.
- History lọc theo ngày, chọn khoảng cho editor/chia sẻ và ledger đề xuất vùng offline còn một số logic Kotlin. Đây là các đợt migration riêng cần giữ hành vi và dữ liệu cũ; chưa tuyên bố toàn bộ nghiệp vụ đã chuyển về Rust.
- Camera, MapLibre, quyền, lifecycle, WorkManager, thông báo, TTS, đăng nhập và Play Billing giữ Kotlin vì dùng API/SDK Android như plan.
- Firebase/Meta/Play Console/deploy vẫn tạm hoãn theo yêu cầu. Không đổi HTML/plan gốc hoặc cấu hình tài khoản người dùng.
