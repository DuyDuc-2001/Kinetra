# Chỉ số cơ thể và calo vận động — 30/12/2026

Task T05/T13, chưa nghiệm thu thiết bị. Luồng user chốt: sau đăng nhập/tiếp tục nhật ký khách và xử lý quyền (kể cả từ chối), mở sheet Chỉ số cơ thể một lần theo hồ sơ. Nếu có popup bật Location thì đợi xử lý popup đó trước. Không chen onboarding vào phiên đang tập/recovery. Người dùng cũ chưa có bản ghi cũng được hỏi một lần sau nâng cấp. Cá nhân có mục mở lại để sửa/xóa.

## Nhập liệu

Phải đủ cả bốn mục hoặc Bỏ qua toàn bộ, không lưu nháp một phần. Cân nặng 30–300 kg, chiều cao 120–230 cm, tối đa một chữ số thập phân; chấp nhận dấu chấm/phẩy. Năm sinh bốn số, tuổi theo năm 18–100; giới tính có Nam/Nữ/Không cung cấp, phải chọn một giá trị. Đây là phạm vi hỗ trợ của mô hình ước tính, không là tiêu chí chẩn đoán sức khỏe.

Mới mở không lỗi đỏ. Sau khi chỉnh sửa rồi rời ô không hợp lệ, OutlinedTextField isError hiện viền đỏ và `*Không hợp lệ`/`*Invalid`. Sửa đúng thì hết lỗi. Lưu ở footer chỉ enabled khi Rust validation xác nhận toàn bộ, và Rust kiểm tra lại khi ghi DB. Không clamp số sai; reject âm, ngoài khoảng, hơn một số lẻ, exponent/non-finite ở parser/validator; kiểm tra năm dùng checked subtraction để tránh overflow. Bỏ qua và Lưu ở cuối sheet; form cuộn riêng và có imePadding. Bỏ qua discard bản nháp; với hồ sơ đang có, không ghi đè thông tin cũ. Xóa toàn bộ cần xác nhận.

## Lưu trữ và hợp đồng

SQLite schema6 thêm bảng body_profiles keyed user_id, JSON toàn bộ hồ sơ hoặc NULL cho trạng thái đã bỏ qua/xóa. Không có row = chưa hỏi. API Rust `body_profile`, `save_body_profile`, `skip_body_profile`, `clear_body_profile`, `validate_body_measurements` xuất qua UniFFI. Skip dùng INSERT OR IGNORE để không vô tình xóa dữ liệu đã lưu. Android namespace account hiện có áp dụng cho database; adoption mang cả namespace. Không bổ sung đồng bộ cloud/iOS/wearable trong lượt này.

Checkpoint buổi mới lưu energy_model_version=1 và energy_weight_kg tại Start. Buổi đang tập dùng cân nặng đã chốt kể cả khi sửa/xóa profile, khôi phục/process restart vẫn giữ hệ số. Bản ghi cũ thiếu trường này dùng model0 với 62/42/25 kcal/km, không tính lại lịch sử. App schema5 cũ sẽ từ chối mở DB schema6; không downgrade bản cũ lên dữ liệu đã nâng cấp. Không xóa dữ liệu để giải quyết downgrade.

## Công thức v1

Ước tính **calo vận động trên mức nghỉ**, không phải tổng calo cơ thể trong cả ngày. Cân nặng nhập thật, hoặc 57 kg tham chiếu quy ước khi bỏ qua. 57 kg không phải trung bình dân số Việt Nam được công bố: STEPS2021 bảngA25 ghi nam60,2kg và nữ53,0kg, mức57 chỉ là fallback sản phẩm. Chiều cao/năm sinh/giới tính được lưu theo yêu cầu nhưng chưa dùng để tăng độ chính xác công thức; UI nói rõ.

- Chạy đường bằng: kg × km.
- Đi bộ đường bằng: 0,5 × kg × km.
- Đạp xe: (MET−1) × 3,5 × kg /200 × phút di chuyển. MET nội suy tuyến tính theo tốc độ trung bình di chuyển qua các điểm tham chiếu km/h→MET: 0→1;8,9→3,5;15→4;17,7→6,8;20,9→8;24,1→10;28,2→12;32,2→16,8. Nội suy là xấp xỉ sản phẩm để tránh nhảy bậc, không phải phương trình đo công suất. Không lấy công thức xe đạp lực kế làm đo chính xác xe ngoài trời.

Không cộng thời gian Pause/GPS chờ/đứng yên vào moving time; không suy đoán năng lượng đoạn GPS chưa đo. Không tính dốc, gió, công suất, nhịp tim; không cam kết độ chính xác cho từng cá nhân. Không áp dụng công thức người lớn cho trẻ em. Cần đánh giá thực địa/tham chiếu wearable trong T14/T16, nhất là người lớn tuổi và điều kiện khác giả định đường bằng.

Tham chiếu: [phương trình ACSM và chuyển đổi MET](https://pacompendium.com/unite-conversions/), [Adult Compendium2024](https://pacompendium.com/wp-content/uploads/2024/01/2024-adult-compendium_1_2024.pdf), [WHO STEPS Việt Nam2021, bảngA25](https://cdn.who.int/media/docs/default-source/ncds/ncd-surveillance/data-reporting/viet-nam/viet_nam_step_2021_report.pdf).

## Kiểm chứng và còn thiếu

65 Rust workspace tests pass (gồm 6 integration body, 2 unit energy, 15 journal,23 session). Kiểm tra biên/thiếu từng trường,NaN/Infinity/i32 overflow, skip/save/clear/reopen, owner isolation, trọng lượng chốt lúc Start, recovery và model cũ sau migration. Android/Rust ABI/UniFFI compile và APK cuối đã build pass; 14 Android/JVM tests pass (3 biểu mẫu,8notification policy,3RemoteViews/publicVersion). Test dialog dùng accessibility semantics; chưa kiểm tra pointer/window routing thật. Chữ ký APK v2/zipalign16KiB pass, xem BUILD_REPORT. Chưa có kiểm chứng điện thoại: login/quyền deny/rotate/kill, switch/adopt namespace thật, bàn phím/font lớn/locale, GPS tiếp tục trong editor, calo trước/sau nâng cấp.
