# Bản đồ ngoại tuyến — đợt hoàn thiện 29/12/2026

Trạng thái cập nhật sau yêu cầu build 29/12/2026: **đã compile/build debug thành công; chưa chạy test hoặc nghiệm thu máy bay trên thiết bị**. Xem [BUILD_REPORT.md](BUILD_REPORT.md). Giữ giao diện Compose/token hiện tại, không sửa HTML/plan gốc.

## Luồng đã nối

- Dùng điểm đầu tiên được core chấp nhận của mỗi phiên; không mở nguồn GPS khác. Sổ lượt đi lưu app-private theo session ID, điểm xuất phát, cờ đã lưu, mã vùng và tên tỉnh/thành. Finish được ghi nhận idempotent; Discard loại phiên khỏi sổ.
- WorkManager tra `countryCode/adminArea` bằng Geocoder Android với locale vi-VN, độc lập hàng đợi GPS. Chưa có mạng/tên vùng thì giữ điểm để thử lại; không tự tải bản đồ. Mã vùng là country + tên admin chuẩn hóa, không phải mã hành chính chính thức. Dịch vụ Geocoder có thể nhận tọa độ điểm xuất phát; không gửi toàn bộ tuyến. Không dùng lưới tọa độ để giả nhận diện tỉnh.
- Lịch sử đã lưu được bổ sung điểm đầu qua kết nối đọc WAL riêng, không chạy phân tích lịch sử trên hàng đợi ghi GPS. Một session chỉ tạo một bản ghi. Phiên không có tuyến không bị gán vùng giả.
- Khi đang Recording tại vùng có ít nhất một buổi đã lưu trước đó, còn quyền journal Trial/Premium và chưa có vùng tải đủ/đang xếp hàng bao phủ điểm xuất phát: gợi ý một lần cho tỉnh/thành. Đánh dấu lần hiển thị trước khi mở dialog để không hỏi lại khi xoay/resume. Để sau/đóng dialog không tạo tác vụ. GPS tiếp tục bên dưới.
- Đồng ý mới tạo vùng bán kính 4 km quanh điểm xuất phát. Dialog nói rõ không phải toàn tỉnh/thành, dự trù tối đa 50 MB + giữ trống 100 MB; có chỉ Wi-Fi/mạng không tính phí. Người dùng vẫn có thể chọn tâm/bán kính 2–12 km thủ công trong Cá nhân/Record → Bản đồ ngoại tuyến.
- Mỗi vùng có tác vụ unique WorkManager với constraint kết nối (UNMETERED khi chọn Wi-Fi), storage-not-low, exponential backoff. Có notification dataSync/progress và nút tạm dừng tải riêng, không tác động tracking service.
- Một native downloader chạy tại một thời điểm, lần lượt tải hai style sáng/tối. Tiến độ chỉ hoàn thành khi cả hai vùng native báo complete. Tài nguyên tải dở nằm trong database MapLibre; worker khôi phục khi tiến trình chạy lại và sửa nốt style còn thiếu. Không tạo lại cùng style khi cancellation xảy ra trong lúc native creation còn chờ callback.
- Tạm dừng được lưu bền; mở lại không tự resume tác vụ đã bị người dùng dừng. Đổi Wi-Fi thay constraint của tác vụ đã đồng ý. Xóa hủy worker trước, tắt native downloader, xóa cả hai style; tombstone ngăn callback tạo chậm làm sống lại vùng đã xóa.
- Quyền được kiểm tra ở tải mới/resume và trong worker mỗi phút. Hết trial ngừng tải mới/tiếp tục; cache đã có vẫn render được và vẫn xóa được. Mất mạng/thiếu bộ nhớ chỉ trì hoãn tải, không Pause buổi tập.

## Dung lượng và nguồn

- Nguồn đang có: OpenFreeMap qua downloader MapLibre mặc định, attribution SDK giữ nguyên. Điều khoản được đọc lại ngày 29/12/2026: https://openfreemap.org/tos/ . Cho phép mỗi lượt tối đa 3.000 tile/50 MB; không tự chia một vùng lớn thành nhiều lượt để vượt giới hạn.
- SDK `setOfflineMapboxTileCountLimit` giới hạn toàn thiết bị, không phải từng vùng. Mã mới đặt ceiling toàn kho riêng; kiểm tra mỗi nhóm gồm cả sáng/tối ở 2.900 tile hoặc 48.000.000 byte để chừa khoảng cho request đang bay. Đây là ngưỡng dừng phía client, chưa được đo bằng tải thật; SDK không cung cấp hard byte cap trước mỗi response.
- Quota mặc định 500 MB, điều chỉnh 100–1.000 MB. Mỗi vùng dành trước 48 MB; chặn thêm vùng/giảm quota nếu không đủ chỗ. Kiểm tra tổng bytes và dung lượng trống trong lúc tải. Cache online riêng tối đa 32 MB. Số bytes hiển thị là tài nguyên SDK báo; có thể tính lặp tài nguyên dùng chung, không phải kích thước file SQLite chính xác.
- Vùng bị vượt giới hạn nguồn giữ phần đã tải để người dùng xóa/chọn nhỏ hơn; không tự retry vô hạn lỗi quota. Lỗi mạng/dung lượng tạm thời giữ consent để retry. Cập nhật vùng hiện thực hiện bằng xóa rồi tải lại có xác nhận; không tự cập nhật dữ liệu khi mở app.
- MapLibre lưu style, sprite, glyph và tile theo definition; cả renderer Live và offline picker dùng cùng style URL/cache. Chỉ coi đủ dữ liệu khi cả hai style complete; vẫn cần nghiệm thu nhãn tiếng Việt và cold start ở chế độ máy bay.

## Giới hạn so với gói tỉnh/thành tự quản trong mục 4.1 của plan

Chưa có catalog/CDN hoặc gói PMTiles/MBTiles do dự án cung cấp. Không giả URL, checksum hoặc phiên bản dữ liệu của provider. Metadata hiện lưu cấu hình/style family và ngày tải, không phải phiên bản snapshot địa lý bất biến. Muốn tải trọn tỉnh/thành, version/checksum manifest, cập nhật nguyên tử giữ gói cũ và ranh giới/mã tỉnh offline ổn định cần nguồn dữ liệu/gói riêng hoặc hợp đồng provider cho vùng lớn. Geocoder hiện có thể thiếu dữ liệu hoặc đổi tên hành chính; khi không xác định được vùng, người dùng vẫn tải thủ công.

## Kiểm tra

- Đối chiếu API trực tiếp trong AAR MapLibre 13.8.1: status tile/byte counts, OfflineManager, LatLng.distanceTo; Android SDK 36 GeocodeListener. Không resolve thêm dependency.
- Kotlin PSI: 43 file nguồn/test không lỗi parse; không phân giải kiểu hoặc compile app.
- `git diff --check` và XML manifest parse.
- Thêm 6 ca Robolectric cho sổ vùng: buổi đầu, buổi chưa lưu/vùng khác, buổi thứ hai, từ chối không lặp, Finish idempotent và chuẩn hóa tên vùng. **Chưa chạy** theo review workflow.

## Nghiệm thu sau khi được yêu cầu build

1. Buổi đầu lưu không popup; buổi thứ hai cùng vùng hiện một lần. Chọn Để sau, xoay/resume, buổi thứ ba không hỏi lại. Đổi vùng tính riêng. Không mạng giữ điểm và ghi GPS bình thường.
2. Đồng ý chỉ Wi-Fi: không tải qua mạng tính phí, có Wi-Fi tiếp tục. Đổi lựa chọn giữa chừng không tạo vùng/style trùng. Thông báo tạm dừng chỉ dừng tải.
3. Kill tiến trình (không force-stop), mở lại/khởi động lại máy: giữ phần dở và consent; pause thủ công vẫn pause. Android force-stop sẽ giữ tác vụ cho đến khi người dùng mở app lại.
4. Tắt mạng giữa tải; đầy bộ nhớ; hết trial; xóa ngay lúc tạo style/tải và mở lại. Không làm thay đổi Recording, đồng hồ hoặc tuyến GPS.
5. Tải đủ cả hai style, cold start/chế độ máy bay: Live sáng/tối có đường, nhãn Việt, font/sprite và attribution. Kéo ra ngoài vùng báo/fallback phù hợp; GPS vẫn ghi.
6. Tải vượt ngưỡng tile/byte, nhiều vùng và hạ quota; quan sát phần headroom thực tế, dung lượng SQLite/RAM/pin. Các con số dung lượng ước tính không được coi là benchmark.
