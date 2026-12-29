# Kinetra

**Chạy bộ · Đi bộ · Đạp xe**

Kinetra là nhật ký vận động cá nhân, giúp bạn ghi lại hành trình, theo dõi kết quả và lưu giữ những khoảnh khắc trong mỗi buổi tập. Chọn môn, bắt đầu di chuyển và xem lại câu chuyện của mình qua tuyến đường, chỉ số, ảnh và video.

> **Đang phát triển trên Android.** iOS, thiết bị đeo và đồng bộ đa thiết bị nằm trong lộ trình; dự án chưa có bản phát hành thương mại.

## Một hành trình, nhiều cách nhìn lại

- **Ghi buổi tập bằng GPS** — theo dõi quãng đường, thời gian, tốc độ/pace và kết quả từng kilomet. Bạn chủ động tạm dừng, tiếp tục và kết thúc buổi tập.
- **Tiếp tục khi không có mạng** — GPS và lưu nhật ký hoạt động độc lập với việc tải bản đồ. Có thể tải vùng bản đồ để dùng ngoại tuyến.
- **Nhật ký bằng ảnh và video** — lưu khoảnh khắc trong buổi tập, chọn ảnh bìa và xem lại theo ngày trên Calendar.
- **Nhìn lại tiến bộ** — tổng hợp 7 ngày, thống kê theo môn, mục tiêu quãng đường tuần và widget màn hình chính.
- **Chia sẻ theo cách của bạn** — Story Editor, ảnh tổng kết tuần/tháng và chia sẻ kết quả cùng những tệp bạn chọn.
- **Dễ dùng mỗi ngày** — tiếng Việt/tiếng Anh, giao diện sáng/tối và thông báo giọng nói theo kilomet.

## Giao diện

<p align="center">
  <img src="docs/ui-review/home-light-360.png" width="235" alt="Minh họa Home Kinetra với tổng quãng đường tuần và buổi tập gần đây" />
  &nbsp;
  <img src="docs/ui-review/live-dark-360.png" width="235" alt="Minh họa màn ghi buổi tập Kinetra ở giao diện tối" />
  &nbsp;
  <img src="docs/ui-review/summary-light-360.png" width="235" alt="Minh họa tổng kết buổi tập Kinetra với tuyến đường và kết quả từng kilomet" />
</p>

*Ảnh minh họa giao diện trong quá trình phát triển, sử dụng dữ liệu mẫu; chưa phản ánh toàn bộ cập nhật mới nhất.*

## Tập luyện và lưu giữ

1. **Chọn môn và bắt đầu** — kiểm tra vị trí, chọn chạy bộ, đi bộ hoặc đạp xe.
2. **Ghi lại buổi tập** — theo dõi chỉ số, chụp ảnh/quay video và điều khiển buổi tập theo nhu cầu.
3. **Xem lại và chia sẻ** — mở lịch sử hoặc Calendar, xem tuyến đường và tạo nội dung tổng kết.

Nhật ký hiện được lưu trên thiết bị. Bạn chọn nội dung muốn chia sẻ; đăng nhập chưa đồng nghĩa với đồng bộ lịch sử lên cloud. Calories được hiển thị dưới dạng ước tính.

## Hướng phát triển

Kinetra dùng giao diện Android native và lõi xử lý Rust, hướng đến cùng một mô hình dữ liệu và trải nghiệm nhất quán trên điện thoại, iOS và thiết bị đeo.

Các mốc tiếp theo tập trung vào:

- Hợp đồng dữ liệu dùng chung và đồng bộ khi có kết nối trở lại.
- Hoàn thiện tài khoản Google/Facebook, Premium và Family, kèm kiểm thử dịch vụ thật.
- Kết nối wearable và phát triển ứng dụng iOS trên nền tảng chung.
- Kiểm thử thực địa, hiệu năng và quyền riêng tư trước khi phát hành.

## Tài liệu dự án

- [Hướng dẫn phát triển](docs/DEVELOPMENT.md) — môi trường, cấu trúc, kiểm thử và build.
- [Kế hoạch thực thi](KINETRA_EXECUTION_PLAN.md) — công việc, thứ tự ưu tiên và điều kiện nghiệm thu.
- [Đặc tả sản phẩm](Kinetra_Plan.md) · [Mẫu giao diện](Kinetra_UI.html) · [Nhận diện](Kinetra_Brand.html).
- [Thông tin thư viện](THIRD_PARTY_NOTICES.md) · [Danh mục tài nguyên](ASSET_REGISTRY.md).
