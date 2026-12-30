# Chính sách quyền riêng tư Kinetra — BẢN NHÁP, CHƯA PHÁT HÀNH

Chủ ứng dụng phải điền và duyệt các mục [TRONG NGOẶC] trước khi công bố. Tài liệu mô tả source hiện tại, không xác nhận app đã được triển khai hoặc kiểm thử production.

Đơn vị vận hành: [TÊN CÁ NHÂN/PHÁP NHÂN, ĐỊA CHỈ]. Liên hệ quyền riêng tư và yêu cầu xóa: [EMAIL/URL]. Ngày hiệu lực: [NGÀY]. Phạm vi thị trường/độ tuổi: [CHỦ ỨNG DỤNG CHỐT].

## Dữ liệu và mục đích

- Vị trí chính xác và vị trí nền: ghi tuyến GPS, quãng đường, thời gian và chỉ số buổi tập. Source hiện tại lưu nhật ký trên thiết bị, không đồng bộ GPS/ảnh/lịch sử lên backend thương mại. GPS tiếp tục hoạt động khi tắt mạng nếu hệ thống cho phép và đã cấp quyền.
- Dịch vụ vị trí hợp nhất: trên máy có Google Play services, app yêu cầu vị trí chính xác từ Fused Location Provider; dịch vụ có thể kết hợp GPS và các nguồn vị trí hệ thống theo thiết lập của thiết bị. Khi dịch vụ không khả dụng, app dùng GPS hệ thống dự phòng. Việc xử lý của Google tuân theo chính sách của Google; cần đối chiếu SDK và khai báo Data safety trước phát hành. Kinetra không gửi tuyến GPS lên backend thương mại qua tích hợp này.
- Camera/microphone: chụp ảnh và quay video buổi tập theo thao tác của bạn. Ảnh, video, ghi chú, ảnh bìa và metadata liên kết nằm trong vùng riêng của ứng dụng. Vị trí media lưu trong database, không chủ động ghi GPS EXIF vào ảnh camera.
- Ảnh do bạn chọn từ thiết bị: dùng cho avatar hoặc nền ảnh chia sẻ khi bạn yêu cầu. App không cần đọc toàn bộ thư viện để đăng nhập.
- Google/Facebook/Firebase: khi bạn chọn đăng nhập, nhà cung cấp xử lý xác thực; Kinetra dùng UID, tên hiển thị và các phương thức đã liên kết. Token đăng nhập được SDK quản lý. Mỗi tài khoản có vùng database/media/avatar/cache riêng trên thiết bị; chuyển nhật ký khách sang tài khoản mới cần lựa chọn rõ của bạn.
- Thanh toán: Google Play xử lý phương thức trả tiền. Backend Kinetra xác minh purchase token, sản phẩm, thời hạn và trạng thái gói; app không thu thập số thẻ hoặc thông tin ngân hàng của người mua.
- Trial: backend dùng mốc bắt đầu và khóa băm danh tính nhà cung cấp để giữ quyền dùng thử nhất quán, tránh khởi động lại trial khi cài lại hoặc liên kết thêm phương thức.
- Family: backend lưu chủ nhóm, UID thành viên và lời mời. Chỉ chia sẻ quyền Premium; chủ nhóm không được đọc nhật ký, ảnh hoặc tuyến của thành viên qua backend này.

## Các dịch vụ liên quan

Firebase/Google, Meta, Google Play và nhà cung cấp bản đồ có chính sách riêng. Khi tải bản đồ online, nhà cung cấp có thể nhận IP và các yêu cầu tile/vùng đang xem. Android Geocoder có thể gửi tọa độ đến dịch vụ geocoding của thiết bị để xác định khu vực đề xuất tải offline. Việc gửi ảnh/video qua Sharesheet do bạn chọn và ứng dụng nhận tệp quyết định cách xử lý tiếp.

Facebook automatic app-event logging và advertising-ID collection được tắt trong cấu hình source hiện tại. Cần xác minh lại toàn bộ SDK/dependency, khu vực xử lý dữ liệu và Data Safety tại bản release thực tế; không coi các điều này là tuyên bố đã qua kiểm toán.

## Lưu giữ và xóa

- Nhật ký được giữ đến khi bạn xóa dữ liệu hoặc gỡ app; gỡ app không tự hủy gói Google Play và không tự xóa tài khoản server. Đổi tài khoản không xóa nhật ký tài khoản trước.
- Luồng xóa tài khoản trong app yêu cầu xác thực lại và xác nhận. Server hủy gia hạn thuê bao trước khi xóa danh tính, xóa nhóm/tư cách Family và xóa dữ liệu tài khoản. Lỗi tạm thời để lại job xóa có thể thử lại; người dùng có thể kiểm tra/hủy gói trực tiếp trong Google Play.
- Khi server xác nhận xóa, app lên lịch dọn vùng nhật ký của tài khoản trước khi mở lại. Nếu hệ thống không xóa được tệp, việc dọn được thử lại ở lần mở sau. Không xóa vùng của tài khoản khác trên cùng thiết bị.
- Khóa băm trial, UID fence và dấu vết băm purchase token sau xóa được giữ tối đa 90 ngày để xử lý trial/giao dịch trùng, rồi được job dọn xóa. Dấu vết giao dịch sau xóa không còn raw token hoặc UID. Cần chủ ứng dụng duyệt chính sách lưu giữ này trước phát hành và bổ sung nghĩa vụ lưu giữ thực tế nếu có.
- Tệp đã xuất, lưu ngoài app hoặc chuyển cho ứng dụng khác không bị app thu hồi/xóa bản sao mà bên nhận đã tạo. Xóa tài khoản làm mất liên kết khôi phục giao dịch, kể cả Lifetime, theo hành vi source hiện tại; chủ ứng dụng phải duyệt rõ quyết định sản phẩm này trước khi bán.

## Lựa chọn của bạn

Bạn có thể tiếp tục dùng nhật ký khách, quản lý quyền vị trí/camera/microphone trong Android Settings, quản lý gói trong Google Play và dùng luồng xóa tài khoản trong app. Từ chối quyền phần cứng làm mất tính năng tương ứng; mất mạng không tự tạm dừng ghi buổi tập.

[ĐIỀN cách gửi yêu cầu truy cập/xuất/xóa dữ liệu ngoài app, đầu mối hỗ trợ, thời gian phản hồi, điều khoản độ tuổi và mô tả xử lý xuyên biên giới phù hợp với đơn vị vận hành/thị trường.]

Bản nháp cần đối chiếu với app/backend đã triển khai, điều khoản SDK và yêu cầu của thị trường/cửa hàng trước khi công bố. Không dùng file này như URL chính sách đã hoàn thiện trên Play Console.


### Chỉ số cơ thể (source 30/12/2026)

Bạn có thể cung cấp toàn bộ cân nặng, chiều cao, năm sinh và giới tính sinh học (gồm lựa chọn không cung cấp giới tính), hoặc bỏ qua toàn bộ. Dữ liệu lưu trong SQLite thuộc hồ sơ trên thiết bị; source hiện chưa sync chỉ số này lên server. Cân nặng dùng để ước tính calo; các mục khác hiện chưa tham gia công thức. Có thể sửa/xóa bộ chỉ số trong Cá nhân; việc xóa không thay đổi hệ số cân nặng đã chốt trong buổi đang tập/lịch sử. Xóa vùng nhật ký/tài khoản hoặc gỡ app sẽ xóa dữ liệu cục bộ tương ứng theo phạm vi được mô tả ở trên. Bản nháp chính sách phải được duyệt lại trước release.
