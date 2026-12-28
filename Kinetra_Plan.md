# Kế hoạch sản phẩm và kiến trúc ứng dụng thể thao

**Đặc tả V1 · bản cập nhật 1.3 · 28/12/2026 · Android Phone trước, dùng chung lõi Rust cho wearable**

Mục tiêu là giúp người dùng bắt đầu tập nhanh, ghi lại hành trình khi mất mạng và xem lại từng ngày qua bản đồ, ảnh và video. Ba môn được hỗ trợ là **chạy bộ, đi bộ và đạp xe**. Điện thoại đủ để hoàn thành một buổi tập.

Tài liệu này là cơ sở lập backlog và nghiệm thu. Mục 1–4 mô tả hành vi sản phẩm. Mục 5–8 là phương án triển khai và kiểm thử. Các thông số hiệu năng là mục tiêu cần đo. Mục 9 ghi những quyết định còn mở.

## 0. Chỉ dẫn cho AI trong VS Code

Đọc hết tài liệu và mở [Kinetra_UI.html](./Kinetra_UI.html) cùng thư mục. Đây là bản mẫu thiết kế tương tác chạy offline. Tên sản phẩm là Kinetra. Giao diện dùng tiếng Việt, nền trắng hoặc đen, màu nhấn xanh dương. Trên desktop có ba khung độc lập để so sánh. App thật chỉ có một phiên tập đang hoạt động trên điện thoại.

1. Đọc AGENTS.md nếu có, kiểm tra git status, SDK, NDK, Rust toolchain, Gradle wrapper và cấu trúc hiện có. Bảo toàn thay đổi của người dùng. Nếu repo trống, tạo Android Kotlin/Compose và Cargo workspace tối thiểu, ghi lại phiên bản công cụ và lệnh build thực tế.
2. Bắt đầu bằng M0, sau đó M1–M2. Viết code, chạy test và sửa lỗi theo từng mốc. Không dừng ở báo cáo kế hoạch. Nếu thiếu thiết bị, chạy test host và replay trước, ghi rõ phần chưa kiểm thử.
3. Dùng HTML để đối chiếu bố cục, khoảng cách, luồng thao tác và trạng thái sáng/tối. Triển khai native, không đóng gói HTML trong WebView. Thông số giả, bản đồ SVG, ảnh mẫu, video giả, điều khiển trial, GPS và nút mở khóa mô phỏng chỉ dành cho demo. Tách dữ liệu mẫu khỏi release.
4. Khi có khác biệt, ưu tiên quy tắc sản phẩm trong Markdown. Chọn UI hệ thống phù hợp khi Android hoặc iOS giới hạn bố cục. Không mô phỏng màn hình khóa bằng cửa sổ đè lên hệ điều hành.
5. Cuối mỗi mốc báo file đã thay đổi, lệnh đã chạy, test đạt/chưa đạt, giới hạn còn lại và việc tiếp theo. Không tự publish, tạo giao dịch thật hoặc đưa khóa ký vào repo.

**Cách xem bản mẫu.** Desktop chọn Màn hình khóa ở thanh trên để đổi khung bên phải, Widget để đổi khung bên trái. Điện thoại chọn Cá nhân → Điều khiển bản mẫu. Trong Live Tracking, biểu tượng điện thoại mở Quick Status. Ổ khóa cạnh Pause chỉ khóa thao tác trong app. Mở Lịch → ngày 28/12 → ảnh → Chèn kết quả để thử Story Editor. Dùng ngày 24/12 để thử video.

### Nhận diện Kinetra và thay đổi v1.3

- Xem [bộ logo](./Kinetra_Brand.html). Dùng [biểu tượng](./Kinetra_Mark.svg) và [chữ thương hiệu](./Kinetra_Wordmark.svg) nguyên tỷ lệ. Giữ K ngược, mũi tên vòng và chữ Kinetra cùng navy #041854 trên nền sáng. Icon nhỏ dùng biểu tượng trắng trên nền navy. Trên ảnh tối đặt wordmark navy trên nền trắng. Giữ màu xanh sáng cho thao tác và đường GPS. Không gõ lại wordmark bằng font gần giống.
- Nếu repo đã có M0–M2, ưu tiên tích hợp nhận diện và mục 3.8 vào kiến trúc hiện tại. Giữ dữ liệu cũ, không đổi application ID, khóa ký hoặc SKU đã phát hành chỉ vì đổi thương hiệu.
- Xem bản tổng kết mẫu tại Lịch hoặc Thống kê → Tạo ảnh tổng kết tuần / tháng. Bản HTML dùng dữ liệu tháng 12/2026. App thật lấy khoảng ngày, phiên đã lưu và GPS từ cơ sở dữ liệu người dùng.

## 1. Phạm vi phát hành

| Giai đoạn | Phạm vi |
|---|---|
| MVP nội bộ | Chọn môn, ghi GPS nền, tạm dừng, khôi phục, lưu offline, xem kết quả và lịch sử |
| V1 Android | Hoàn thiện Calendar, camera, bản đồ offline, thống kê, thông báo giọng nói, chia sẻ, dùng thử và các gói mua |
| Sau V1 | Ghost Racing, lập tuyến, video hành trình, ứng dụng Wear OS, iOS và Apple Watch theo kết quả thử nghiệm |
| Ngoài phạm vi hiện tại | Mạng xã hội, huấn luyện AI, lưu video đám mây không giới hạn, kết nối trực tiếp thiết bị từng hãng |

**Giới hạn dữ liệu cơ thể.** Chỉ hiển thị calories ước tính. Không thu thập cân nặng, nhịp tim, SpO₂, BMI, VO₂ Max, giấc ngủ hoặc chỉ số phục hồi. Số bước là chỉ số vận động. Calories dùng môn, thời gian di chuyển, tốc độ và hệ số tham chiếu. Giao diện luôn ghi “ước tính”.

### Điều hướng

| Tab | Trải nghiệm chính |
|---|---|
| Home | Tổng quan gần đây, buổi tập gần nhất, nút bắt đầu nhanh |
| Calendar | Lịch tháng, chi tiết ngày, ảnh và video. Hết quyền thì hiện giới thiệu Premium, không lộ ảnh thu nhỏ |
| Record | Chọn môn, kiểm tra GPS, đếm ngược, theo dõi trực tiếp, camera, tạm dừng và kết thúc |
| Insights | Thống kê cơ bản và kỷ lục cá nhân |
| Profile | Thiết lập, bản đồ đã tải, dung lượng, tài khoản, khôi phục giao dịch và Family |

Lịch sử dạng danh sách phải mở được từ Home ngay cả khi Calendar bị khóa.

## 2. Quyền sử dụng và giá

### Bảng giá Việt Nam

| Gói | Giá | Chu kỳ | Tài khoản |
|---|---:|---|---:|
| Free | 0đ | Không giới hạn | 1 |
| Dùng thử | 0đ | 3 ngày | 1 |
| Monthly | 49.000đ | Tháng | 1 |
| Yearly | 499.000đ | Năm | 1 |
| Family Yearly | 1.499.000đ | Năm | 4 |
| Lifetime | 1.499.000đ | Mua một lần | 1 |
| Family Lifetime | 3.499.000đ | Mua một lần | 4 |

Các gói trả phí mở cùng một bộ tính năng. Family gồm một chủ nhóm và tối đa ba thành viên. Mỗi người có lịch sử, lịch, vị trí và thư viện riêng. Chủ nhóm quản lý lời mời và thành viên, không có quyền xem dữ liệu tập luyện của người khác.

### Ma trận tính năng

| Nhóm | Trial | Free sau 3 ngày | Trả phí |
|---|---|---|---|
| Ba môn, GPS online/offline, chạy nền, tắt màn hình | Có | Có | Có |
| Chỉ số cơ bản, tự động tạm dừng/tiếp tục, khôi phục phiên | Có | Có | Có |
| Bản đồ online, đường GPS, danh sách lịch sử, tổng kết và thống kê cơ bản | Có | Có | Có |
| Quick Status cơ bản, Pause/Resume, kết thúc có xác nhận, widget cơ bản | Có | Có | Có |
| Camera từ màn hình khóa, tùy chỉnh chỉ số và bố cục Quick Status | Có | Khóa | Có |
| Đặt và đổi ảnh đại diện | Có | Có | Có |
| Ảnh tổng kết tuần/tháng, nhiều kết quả, nền Lịch hoặc Gallery | Có | Khóa | Có |
| Chia sẻ một hoặc nhiều ảnh/video từ lịch | Có | Khóa | Có |
| Lịch tháng, lịch ảnh, nhật ký theo ngày | Có | Khóa | Có |
| Chụp ảnh, quay video, xem ảnh/video trong app, album, ảnh bìa, điểm ảnh trên tuyến | Có | Khóa | Có |
| Share Card kể cả mẫu cơ bản, xuất tuyến nền trong suốt | Có | Khóa | Có |
| Kỷ lục cá nhân, màn hình tùy chỉnh | Có | Khóa | Có |
| Audio Coach mỗi kilomet: quãng đường và pace/tốc độ hiện tại | Có | Khóa | Có |
| Tải và cập nhật bản đồ offline | Có | Khóa | Có |
| Ghost Racing, lập tuyến, video hành trình, wearable khi phát hành | Có | Khóa | Có |

**Vòng đời quyền.** Dùng thử 72 giờ tính từ khi bắt đầu buổi tập đầu tiên, không yêu cầu thẻ và không tự thu tiền. Hết hạn thì chuyển về Free. Nếu hết hạn giữa buổi, cho phép hoàn tất và lưu buổi đang diễn ra. Khóa tính năng từ buổi tiếp theo. Mua hoặc khôi phục giao dịch sẽ mở lại dữ liệu đã lưu.

Không xóa ảnh, video hay lịch sử khi hết hạn. Kiểm tra quyền ở cả màn hình và thao tác, kể cả đường dẫn trực tiếp, thông báo và bộ nhớ đệm. Quyền xem ảnh trong app tách biệt với quyền quản lý dữ liệu gốc. Đề xuất vẫn cho phép xuất bản sao hoặc xóa dữ liệu cá nhân. Ảnh đã xuất sang thư viện hệ thống nằm ngoài phạm vi khóa của app.

## 3. Luồng tập luyện và nhật ký

### 3.1 Ghi buổi tập

1. Chọn môn, kiểm tra quyền vị trí, hiển thị chất lượng GPS và đếm ngược 3–2–1. Phân biệt trạng thái đang ghi với trạng thái đã có tọa độ hợp lệ.
2. Hiển thị thời gian, quãng đường, pace hoặc tốc độ. Vuốt giữa bản đồ và thông số. Có khóa chống chạm nhầm, điều khiển từ thông báo và chế độ tiết kiệm pin.
3. Tự động tạm dừng khi đứng yên. Khi người dùng chủ động Pause, chỉ Resume thủ công mới được ghi tiếp. Không nối đường qua đoạn mất GPS dài hoặc khoảng tạm dừng.
4. Khi kết thúc, xác nhận lưu hoặc bỏ. Lưu kết quả trước khi dựng biểu đồ, ảnh thu nhỏ và thẻ chia sẻ.

| Chỉ số | Chạy bộ và đi bộ | Đạp xe |
|---|---|---|
| Tuyến GPS, quãng đường, tổng thời gian, thời gian di chuyển và tạm dừng | Có | Có |
| Tốc độ tức thời khi đang ghi | Chạy có, đi bộ ẩn | Có |
| Pace hiện tại, trung bình, tốt nhất theo split | Có | Ẩn |
| Số bước | Khi có cảm biến và quyền | Ẩn |
| Độ cao, tổng lên/xuống, lap, split, calories ước tính | Có nếu đủ dữ liệu | Có nếu đủ dữ liệu |

Tổng kết không thêm tốc độ tức thời. Giữ tốc độ trung bình của đạp xe. Tổng kết hiển thị tuyến, chỉ số chính và kết quả từng km. Premium bổ sung kỷ lục và ảnh. Audio Coach thông báo ở mỗi mốc kilomet nguyên cho cả ba môn: đọc quãng đường cùng pace hiện tại khi chạy/đi bộ, hoặc tốc độ hiện tại khi đạp xe. Không có giáo án tập luyện, mục tiêu theo buổi hay bài tập ngắt quãng trong V1.

### 3.2 Camera và Calendar

- Camera chỉ mở từ một phiên tập đang diễn ra. Hỗ trợ camera trước/sau, zoom và flash tùy thiết bị. Không cung cấp bộ chọn Gallery, nhập qua chia sẻ từ app khác hoặc bổ sung media sau khi kết thúc.
- Mở camera không tự dừng tracking. Auto Pause có thể kích hoạt khi người dùng đứng yên. Ảnh vẫn gắn với phiên hiện tại. Từ chối quyền camera hoặc hết bộ nhớ không làm mất đường chạy.
- Mỗi tệp gắn với mã phiên, thời điểm, quãng đường và tọa độ hợp lệ gần thời điểm chụp. Khi GPS không đủ tin cậy, vẫn lưu tệp và bỏ trống vị trí. Không cho sửa thời gian hay tọa độ gốc trong app.
- Calendar mở cả tháng, chuyển tháng/năm, về hôm nay và lọc theo môn. Mỗi ô ngày hiển thị tổng quãng đường, môn và ảnh đại diện nếu có. Tổng tháng gồm số buổi, quãng đường, thời lượng và calories.
- Chạm ngày để xem tất cả buổi theo giờ. Mỗi buổi có tuyến, split, ghi chú, ảnh và video riêng. Chạm điểm ảnh trên bản đồ để mở đúng media. Chỉ chọn ảnh bìa từ ảnh đã chụp trong buổi đó.
- Share Card dùng ảnh của phiên hoặc mẫu đồ họa. Hỗ trợ bố cục 1:1, 4:5, 9:16 và 16:9. Cho phép ẩn vị trí đầu/cuối và loại metadata vị trí trước khi chia sẻ.

### 3.3 Live Tracking và Quick Status · P0

| Môn | Hàng chính trong app | Hàng phụ | Thông báo khi khóa |
|---|---|---|---|
| Chạy | Km và km/h hiện tại | Thời gian, pace/km, kcal ước tính | Km, km/h, pace, thời gian, kcal |
| Đi bộ | Km | Thời gian, pace/km, kcal ước tính | Km, pace, thời gian, kcal |
| Đạp xe | Km và km/h hiện tại | Thời gian, km/h trung bình, kcal ước tính | Km, km/h hiện tại và trung bình, thời gian, kcal |

- Tốc độ hiện tại màu xanh, một số lẻ. Dùng nguồn GPS đáng tin cậy hoặc ước lượng qua cửa sổ ngắn. Tạm dừng hiện 0,0 km/h. Khi mất tín hiệu, hiện “—”, không cộng khoảng cách giả. Không tính pace khi quãng đường bằng 0.
- Rust xuất snapshot có sessionId, revision, sport, phase, gpsQuality, elapsedMs, movingMs, distanceM, speedMps tùy chọn, paceSecPerKm, avgSpeedMps và estimatedKcal. Màn hình app và thông báo cùng đọc snapshot. UI có thể làm mới mỗi giây, thông báo cập nhật theo khả năng OS. Tránh bật GPS thứ hai hoặc đánh thức thiết bị chỉ để cập nhật đồng hồ.
- Trạng thái mất GPS độc lập với trạng thái Pause. Tự phục hồi khi tín hiệu tốt lại. Mất GPS không được tự hủy Pause thủ công.

| Trạng thái | Hành động hợp lệ |
|---|---|
| Recording | Pause, camera nếu có Premium và đã mở khóa |
| AutoPaused | Resume hoặc tự tiếp tục khi di chuyển |
| ManualPaused | Resume, Finish sau mở khóa và xác nhận |
| GPS lost khi ghi | Báo mất GPS, vẫn cho Pause |
| Finished | Ngừng dịch vụ ghi, xóa thông báo đang ghi, mở tổng kết từ thông báo đã lưu nếu được phép |

**Android trước.** Khởi động foreground service loại location từ thao tác rõ ràng khi app hiển thị và đã có quyền. Kiểm tra khai báo service, quyền vị trí, quyền thông báo và yêu cầu tương ứng target SDK. Dùng notification channel và ongoing notification làm phương án chính. Chỉ bật Live Updates khi thiết bị, phiên bản và trường hợp sử dụng đủ điều kiện. Không phụ thuộc HyperIsland, AOD hay khả năng ghim. Khi bị ẩn thông báo, app vẫn cần có điều khiển trong giao diện chính theo quyền OS cấp.

Action phải gắn đúng mã phiên, kiểm tra quyền và trạng thái hiện tại, xử lý lệnh trùng an toàn. Dùng PendingIntent tường minh, bất biến khi phù hợp. Camera mở qua Activity sau xác thực hệ thống, không kích hoạt camera ngầm. Không đưa ảnh, tọa độ hoặc đường chạy lên màn hình khóa. Hỗ trợ chế độ riêng tư chỉ hiện trạng thái. Các nút, màu và số dòng thực tế do OS quyết định. Android notification thu gọn ưu tiên môn, thời gian và quãng đường.

**iOS sau V1.** Thiết kế adapter ActivityKit và WidgetKit cho Live Activities. Dynamic Island tùy thiết bị. Khi thao tác không được hỗ trợ thì mở đúng màn hình trong app. Xác minh lại tài liệu chính thức trước khi triển khai từng nền tảng.

### 3.4 Widget màn hình chính · P1

Hiện tổng km, số buổi, thời lượng và tiến độ 7 ngày. Lấy mục tiêu đã cấu hình, không cố định 35 km. Chạm một trong ba môn mở Record với môn đã chọn và kiểm tra quyền trước khi ghi. Nếu có phiên hiện tại chỉ mở lại phiên đó. Làm mới widget sau khi lưu, xóa phiên hoặc đổi tài khoản. Không dùng widget để chạy GPS.

### 3.5 Story Editor · P0 cho chia sẻ ảnh/video

1. Mở từng ảnh hoặc video của buổi tập từ lịch hoặc chi tiết. Nút **Chèn kết quả** bật lớp kết quả, **Gỡ kết quả** ẩn lớp. Dữ liệu lấy từ toàn buổi đã lưu, không lấy mốc tại lúc chụp.
2. Thứ tự cố định gồm quãng đường, pace trung bình phút/km, thời gian, nét GPS và logo thương hiệu. Không chèn độ cao tăng, vận tốc hay kcal. Story đạp xe vẫn dùng pace theo yêu cầu riêng của mẫu chia sẻ. Mặc định đề xuất tính pace bằng movingSeconds / distanceKm và hiển thị thời gian di chuyển. Làm tròn giây trước khi tách phút và giây.
3. Kéo một ngón theo cả X/Y, chụm hai ngón quanh tâm cử chỉ hoặc chỉnh thanh 40–180%. Giới hạn hộp kết quả trong khung. Đặt lại về 100% và vị trí mặc định. Lưu enabled, centerX, centerY, scale theo mediaId và tỷ lệ khung, tọa độ chuẩn hóa 0–1. Không ghi đè tệp gốc.
4. Rust chuẩn hóa và đơn giản hóa nét GPS, giữ tỷ lệ, tách đoạn khi mất tín hiệu, xử lý tuyến quá ngắn và không có GPS. Dùng cùng phép biến đổi cho preview và export. Ưu tiên Story 9:16, ảnh PNG 1080×1920. Video thật cần giữ thời lượng, hướng và âm thanh gốc nếu có. Xuất nền có tiến độ, hủy và xử lý thiếu bộ nhớ. Không dùng ảnh tĩnh thay cho video production.
5. Tôn trọng lựa chọn ẩn đầu/cuối tuyến khi xuất và loại thông tin tọa độ khỏi metadata chia sẻ. Kiểm tra quyền Premium cả khi mở editor lẫn khi xuất.

### 3.6 Ảnh đại diện · V1

- Cá nhân → chạm ảnh có huy hiệu camera hoặc Đổi ảnh → Chọn ảnh từ thiết bị. Cho phép đặt lại ảnh mặc định. Free và Premium đều dùng được.
- Dùng trình chọn ảnh hệ thống chỉ lấy một ảnh. Ngoài hồ sơ, Gallery chỉ được dùng để chọn ảnh nền cho tổng kết ở mục 3.8. Tuyệt đối không mở đường nhập ảnh/video từ Gallery vào buổi tập.
- Hiển thị hình tròn, cắt vuông ở giữa và xử lý đúng chiều. Tạo bản thu nhỏ đã loại metadata vị trí. Lưu riêng theo userId, cập nhật Home và Profile ngay. Production phải giữ ảnh sau khi mở lại app, bản HTML chỉ lưu trong phiên. Không tự tải ảnh lên server hoặc chia sẻ với Family.

### 3.7 Chia sẻ từ Calendar · V1

1. Lịch → nút chia sẻ trên thanh tiêu đề → mặc định xem ngày đang chọn. Nếu ngày trống, xem cả tháng. Có thể mở phạm vi tháng và chọn từ nhiều ngày, nhiều buổi. Chỉ hiển thị media do người dùng hiện tại ghi trong app.
2. Cho phép chọn một hoặc nhiều ảnh, video hoặc cả hai. Hiển thị thứ tự chọn, số lượng, ngày, thời lượng video, Chọn tất cả và Bỏ chọn. Thu hẹp phạm vi thì loại mục ngoài phạm vi. Vô hiệu hóa gửi nếu chưa chọn. Không cho gửi tệp bị ẩn.
3. Chia sẻ bản sao không chèn kết quả theo mặc định. Muốn chèn thông số thì dùng Story Editor riêng. Không sửa bản gốc. Loại metadata vị trí và không đính kèm đường GPS, ghi chú hay ảnh đại diện ngoài ý muốn.
4. Android dùng Sharesheet, ACTION_SEND cho một tệp, ACTION_SEND_MULTIPLE cho nhiều tệp, MIME theo loại, content URI qua FileProvider, ClipData và quyền đọc tạm thời. iOS dùng UIActivityViewController. Không buộc cài SDK mạng xã hội. Chỉ chuyển cho ứng dụng do người dùng chọn. Không tự đăng bài.
5. Xử lý hủy, tệp mất, thiếu dung lượng, giới hạn số lượng/định dạng của app nhận. Cho phép chọn lại, tách nhóm hoặc lưu bản sao. Với video lớn chỉ stream tệp, không nạp cả album vào RAM. Dọn tệp tạm an toàn sau khi bên nhận có đủ thời gian đọc.
6. Prototype dùng Web Share khi hỗ trợ, nếu không thì tải một tệp hoặc ZIP. Video MP4 là mẫu mô phỏng. Production dùng video thật. Kiểm tra entitlement khi vào và trước khi gửi.

### 3.8 Ảnh tổng kết tuần/tháng · V1

**Mục tiêu.** Tạo một ảnh gồm nhiều cụm kết quả độc lập trên cùng một nền, mỗi cụm ứng với một buổi. Đây là chức năng xuất ảnh, khác với gửi nhiều tệp gốc ở mục 3.7. Mặc định áp dụng cùng quyền Trial/Premium với Share Card.

1. Từ Lịch hoặc Thống kê, chọn tuần (thứ Hai đến Chủ nhật) hoặc tháng theo lịch. Hỗ trợ đổi kỳ, kể cả tuần qua tháng/năm. Lấy ngày địa phương lúc bắt đầu phiên. Mỗi phiên đã lưu của chủ tài khoản xuất hiện đúng một lần, kể cả nhiều phiên trong ngày.
2. Mặc định chọn tất cả trong kỳ. Cho chọn từng buổi, chọn tất cả, bỏ chọn. Hiện ngày, giờ, môn và quãng đường để phân biệt. Tính lại số buổi, tổng quãng đường và thời gian từ tập đã chọn. Rỗng thì giải thích và khóa xuất.
3. Chọn một ảnh nền từ Calendar của chính người dùng hoặc trình chọn ảnh hệ thống Gallery. Không yêu cầu quét thư viện, không nhập vào media của phiên, không ghi nhận thêm hoạt động. Nếu hủy hay giải mã lỗi, giữ nguyên nền trước. Chuẩn hóa chiều ảnh, crop cover, tăng tương phản bằng lớp tối. Ảnh nhập và bản xuất không mang theo EXIF GPS. Chỉ dùng bản sao tạm. Không gửi nền lên server.
4. Mỗi cụm hiển thị ngày, môn, km, pace trung bình phút/km, thời gian di chuyển và nét GPS của chính buổi đó. Không hiển thị tốc độ, độ cao hoặc kcal. Không trộn các tuyến. Nếu quãng đường bằng 0 thì pace là “—”. Khi thiếu GPS, ẩn nét, không tự tạo tuyến thay thế. Áp dụng ẩn đầu/cuối cho từng tuyến.
5. Bố cục 4:5, tối đa 12 cụm/trang theo mặc định, phân trang rõ và không âm thầm bỏ dữ liệu. Tổng ở đầu ảnh tính theo toàn bộ lựa chọn. Kéo từng cụm theo X/Y, điều chỉnh cỡ chung 60–135%, đặt lại bố cục. Giữ vùng tiêu đề và Kinetra ở chân ảnh. Lưu tọa độ chuẩn hóa theo activityId, trang, tỷ lệ. Kiểm tra tràn và cảnh báo nếu chồng lấn trước khi xuất.
6. Preview và xuất dùng cùng mô hình bố cục. Bản mẫu tải hoặc chia sẻ trang hiện tại dưới dạng PNG 1440 × 1800. Production bổ sung Xuất tất cả trang, hiển thị số trang đã xuất và cho gửi qua Sharesheet. Ưu tiên render từng trang để giới hạn RAM. Không tự đăng bài.
7. Rust nhận khoảng ngày, ID người dùng và danh sách ID phiên, trả về snapshot chỉ số, tổng và các polyline đơn giản hóa theo phiên. Compose xử lý chọn ảnh, kéo, thanh cỡ và vẽ canvas. Dữ liệu ảnh không đi qua FFI. Hủy xuất và dọn tệp tạm khi đổi tài khoản. Không đưa ảnh mẫu HTML hay GPS giả vào production.

## 4. GPS offline và tải bản đồ theo khu vực

**Ghi GPS luôn hoạt động độc lập với bản đồ.** Khi mất Internet và chưa có bản đồ, vẽ tuyến trên nền đơn giản, tiếp tục lưu điểm và chỉ số. Không chờ máy chủ, tải bản đồ hay xác thực thanh toán để bắt đầu ghi.

| Tình huống | Hành vi |
|---|---|
| Buổi đầu tại một tỉnh/thành | Ghi bình thường. Sau khi lưu thành công, ghi nhận khu vực. Không tự tải, không hiện đề xuất |
| Bắt đầu buổi thứ hai cùng khu vực, còn Trial hoặc Premium | Nếu chưa có bản đồ, hiện đề xuất một lần. Tracking tiếp tục bên dưới |
| Đồng ý | Hiển thị dung lượng dự kiến, tùy chọn chỉ Wi-Fi, xếp tác vụ tải nền và thông báo tiến độ |
| Từ chối | Tiếp tục tập, không tải và không hỏi lại mỗi buổi. Có thể tải thủ công trong Settings |
| Đã tải hoặc đang tải | Không hiện đề xuất trùng, dùng bản đồ cục bộ hoặc tiếp tục tác vụ |
| Mất mạng hoặc thiếu dung lượng | Chỉ xếp hàng nếu đã đồng ý. Tiếp tục phần tải dở khi đủ điều kiện. Báo nếu thiếu bộ nhớ |
| Free sau trial | Không đề xuất tải miễn phí. Vẫn ghi GPS, dùng hoặc xóa bản đồ đã tải. Tải mới và cập nhật yêu cầu nâng cấp |
| Sang khu vực mới | Theo dõi số buổi riêng cho tỉnh/thành mới |

**Nội dung đề xuất trên màn hình**

> **Tải bản đồ TP.HCM để dùng khi offline?**
>
> Bạn vẫn có thể ghi hành trình bằng GPS nếu bỏ qua. Bản đồ cần khoảng {dung_lượng} dung lượng trống.
>
> ☐ Chỉ tải qua Wi-Fi
>
> **Tải bản đồ** · **Để sau**

Lưu mã vùng ổn định, số buổi đã hoàn thành, trạng thái đồng ý, phiên bản bản đồ, tiến độ và dung lượng. Ưu tiên vùng xuất phát. Nếu chưa xác định được vùng, lưu tọa độ để xử lý sau. Không tự tải khi tìm ra vùng. Dùng nguồn bản đồ cho phép lưu offline và kiểm tra quyền phân phối trước phát hành.

### 4.1 Nguồn bản đồ và quyền phân phối

Dùng MapLibre Native để render, dữ liệu OSM có thể lấy từ Geofabrik. Thử pipeline PBF → vector tiles → gói tỉnh/thành → kho lưu trữ/CDN của dự án. So sánh PMTiles và MBTiles bằng thử nghiệm đọc thực tế trên Android trước khi chốt. Có thể dùng nhà cung cấp khác nếu hợp đồng cho phép offline và phân phối thương mại. Không tải hàng loạt từ máy chủ tile công cộng OSM.

Manifest cần regionId, version, bounds, dung lượng, checksum, URL và attribution. Xác thực file tải về trước khi thay gói cũ. Đóng gói đủ style sáng/tối, font, glyph và sprite để hiển thị tiếng Việt khi bật chế độ máy bay. Hiển thị © OpenStreetMap contributors với liên kết thích hợp, rà nghĩa vụ ODbL với dữ liệu phái sinh. Tách GPS của người dùng khỏi dữ liệu nền.

## 5. Kiến trúc Rust Core và Native UI

**Nguyên tắc thiết kế.** Rust xử lý thuật toán và logic có thể kiểm thử độc lập. Android quản lý phần cứng, vòng đời, giao diện và quyền. Mỗi phiên chỉ có một nơi quyết định trạng thái ghi. Màn hình có thể đóng, mở lại hoặc đổi cấu hình mà không tạo phiên mới.

~~~mermaid
flowchart TD
    UI[Compose UI] --> S[Android Tracking Service]
    GPS[GPS và cảm biến] --> S
    S --> F[UniFFI]
    F --> R[Rust Session Engine]
    R --> M[GPS và Metrics]
    R --> DB[(SQLite)]
    R --> A[Analytics và Calendar]
    C[CameraX] --> FS[Media cục bộ]
    C --> F
    R --> V[Snapshot phiên]
    V --> UI
    W[Wear adapter tương lai] -.-> F
~~~

### 5.1 Phân công module

| Thành phần | Trách nhiệm |
|---|---|
| Rust · shared-models, activity-engine | Kiểu dữ liệu, mã phiên, thời gian, chuyển trạng thái, xử lý lệnh trùng |
| Rust · gps-engine, metrics-engine | Lọc nhiễu, phát hiện đứng yên, tính quãng đường, pace, tốc độ, độ cao, split và calories |
| Rust · statistics, calendar | Tổng hợp ngày/tháng và kỷ lục cá nhân |
| Rust · storage, media, maps | SQLite qua rusqlite, liên kết metadata với phiên, quy tắc đề xuất bản đồ |
| Rust · entitlement, sync-models | Quyết định quyền từ trạng thái đã xác thực, kiểu dữ liệu đồng bộ cho wearable |
| Rust · ffi | API UniFFI cho Kotlin và Swift, mã lỗi, snapshot và phiên bản hợp đồng |
| Android · Kotlin, Compose, MVI | Giao diện, điều hướng, permission, trạng thái hiển thị |
| Android · dịch vụ nền | Foreground Service, GPS, cảm biến, notification, TextToSpeech |
| Android · camera và bản đồ | CameraX, Media3, mã hóa phần cứng, MapLibre Native, WorkManager cho tải nền |
| Backend và cửa hàng | Xác thực giao dịch, khôi phục quyền, quản lý Family. Google Play Billing trước, StoreKit sau |

Khởi đầu với Cargo Workspace trong thư mục core, Android trong android, dữ liệu kiểm thử trong tests/fixtures và benchmark trong benchmarks. Có thể gộp nhiều module vào cùng crate lúc đầu. Không đưa phụ thuộc Android vào thuật toán Rust.

### 5.2 Hợp đồng giữa nền tảng và core

| Đầu vào hoặc đầu ra | Nội dung tối thiểu |
|---|---|
| SessionCommand | Mã phiên, mã lệnh, môn, Start, Pause, Resume, Finish hoặc Discard |
| LocationSample | Nguồn thiết bị, số thứ tự, thời gian đơn điệu, UTC, tọa độ, sai số, tốc độ và độ cao nếu có |
| MediaCaptured | Mã tệp, mã phiên, thời điểm chụp, loại tệp và tham chiếu cục bộ |
| ActivitySnapshot | Trạng thái, chỉ số tích lũy, chất lượng GPS, phần tuyến mới và sự kiện lap |
| AccessSnapshot | Trạng thái Trial, Free hoặc Paid, thời hạn nếu có, nguồn xác thực và lần kiểm tra gần nhất |

Gọi qua FFI theo sự kiện hoặc lô nhỏ. Không truyền toàn bộ tuyến hay byte video qua FFI mỗi lần cập nhật. Rust xử lý tuần tự theo phiên. UI chỉ nhận dữ liệu cần vẽ. Lưu mốc thời gian UTC để hiển thị lịch và dùng đồng hồ đơn điệu để đo khoảng thời gian trong cùng một lần khởi động thiết bị.

### 5.3 Máy trạng thái phiên tập

~~~mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Preparing
    Preparing --> Recording
    Preparing --> Idle
    Recording --> AutoPaused
    AutoPaused --> Recording
    Recording --> ManualPaused
    AutoPaused --> ManualPaused
    ManualPaused --> Recording
    Recording --> Finishing
    AutoPaused --> Finishing
    ManualPaused --> Finishing
    Finishing --> Saved
    Finishing --> Discarded
    Saved --> Idle
    Discarded --> Idle
~~~

Lưu checkpoint để khi tiến trình bị dừng, app có thể đề nghị tiếp tục hoặc kết thúc phiên chưa hoàn tất. Đánh dấu khoảng gián đoạn, tránh cộng thêm quãng đường không quan sát được. Lệnh Finish lặp lại chỉ tạo một kết quả.

### 5.4 Chuẩn bị wearable ngay trong V1

- Tách nguồn GPS, cảm biến, đồng hồ thời gian và nơi lưu khỏi thuật toán. Dùng nguồn giả lập để kiểm thử core mà không cần điện thoại.
- Mỗi sự kiện có device ID, session ID và số thứ tự. Chuẩn bị đồng bộ theo lô và loại trùng khi gửi lại.
- Cho phép build lõi tối thiểu không kéo theo camera, giao diện lịch hoặc bộ bản đồ. Kiểm tra build thử trên kiến trúc mục tiêu trước khi cam kết hỗ trợ đồng hồ.
- Chưa triển khai ghép đôi Bluetooth, UI đồng hồ, đồng bộ trực tiếp hoặc tích hợp API từng hãng. Ưu tiên thử nghiệm Wear OS sau khi luồng điện thoại ổn định.

## 6. Lưu trữ và hiệu năng

| Nhóm bảng SQLite | Dữ liệu và quy tắc |
|---|---|
| activities, activity_events, checkpoints | Chủ sở hữu, môn, múi giờ khi bắt đầu, trạng thái và mốc khôi phục |
| gps_points, laps, activity_summaries | Chỉ mục theo phiên và thứ tự điểm. Ghi theo giao dịch nhỏ, tính chỉ số tăng dần |
| media | Mã phiên, đường dẫn tệp riêng, thumbnail, thời gian, vị trí có thể trống, quãng đường |
| daily_statistics, monthly_statistics, personal_records | Tổng hợp từ phiên đã lưu, tính lại khi xóa phiên, phân tách theo người dùng và môn |
| offline_regions, region_preferences | Số buổi, lựa chọn tải, phiên bản, dung lượng và tiến độ |
| users, entitlements, trial_status, app_settings | Cấu hình và quyền lưu cục bộ. Backend quản lý giao dịch và thành viên Family |

Ảnh/video nằm trong vùng lưu riêng của app. Tạo thumbnail bất đồng bộ và tải khi cần. Cảnh báo người dùng về nguy cơ mất dữ liệu khi gỡ app nếu chưa xuất bản sao. Tránh ghi tọa độ hoặc đường dẫn media vào log chẩn đoán.

### Mục tiêu kiểm thử ban đầu

| Chỉ số | Mục tiêu | Cách đo |
|---|---|---|
| Mở app lạnh / ấm | < 800 / 300 ms | Macrobenchmark trên release build |
| Phản hồi nút Start | < 200 ms | Từ thao tác đến phản hồi UI, tách thời gian đếm ngược và GPS fix |
| Xử lý một mẫu GPS | < 5 ms | Criterion và replay cùng tập dữ liệu |
| Home / Calendar / truy vấn lịch sử | < 200 / 150 / 100 ms | Đo với dữ liệu nhiều tháng và thumbnail |
| Mở camera | < 500 ms | Từ thao tác đến khung preview đầu tiên sau khi đã cấp quyền |
| Bộ nhớ khi tắt màn hình | < 100 MB PSS | dumpsys meminfo trong phiên dài |
| Hao pin tắt / bật màn hình | < 5% / 12% mỗi giờ | Cố định thiết bị, độ sáng, mạng, thời lượng và tuyến |
| Sai số quãng đường ngoài trời thoáng | < 2% | Chạy lặp trên tuyến có chiều dài tham chiếu |
| Dung lượng tải app | < 50 MB | Đo gói phát hành theo ABI, tách dữ liệu bản đồ |

Đo p50 và p95 cho độ trễ. Dùng Perfetto và Simpleperf tìm đoạn chậm trước khi tối ưu. So sánh chi phí FFI, CPU và pin trước/sau từng thay đổi. Tắt vẽ bản đồ khi màn hình tắt. Đánh giá bộ lọc GPS trên cùng tuyến để tránh làm mất góc cua hoặc cộng khoảng cách khi đứng yên.

## 7. Lộ trình triển khai

| Mốc | Công việc | Điều kiện hoàn thành |
|---|---|---|
| M0 · Nền tảng | Cargo Workspace, Kotlin, UniFFI, CI, mẫu GPS, build release | Android gọi Rust và nhận snapshot từ tuyến giả lập |
| M1 · Lõi dùng chung | Máy trạng thái, GPS, chỉ số, lap, auto pause, mô hình nguồn thiết bị | Replay ba môn cho kết quả lặp lại được, loại mẫu trùng và nhiễu |
| M2 · MVP điện thoại | Dịch vụ nền, SQLite, khôi phục, Record, lịch sử, tổng kết | Ghi trọn buổi khi tắt màn hình và mất mạng, mở lại được kết quả |
| M2b · Quick Status P0 | Notification và action dùng chung snapshot | Khóa màn hình thật, thử pause/resume, GPS lost, kết thúc và stale action |
| M3 · Nhật ký | Camera, video, Calendar, album, điểm ảnh trên tuyến | Hai buổi cùng ngày hiển thị đúng ảnh và video, không nhập Gallery |
| M4 · Bản đồ | Bản đồ online, nhận diện vùng, popup lần hai, tải nền, quản lý dung lượng | Từ chối không tải, đồng ý tải được, kiểm tra lại bằng chế độ máy bay |
| M5 · Premium | Quyền truy cập, thống kê cơ bản, audio mỗi kilomet, mục tiêu tuần, share card, dùng thử, giao dịch và Family | Kiểm thử đủ năm gói trả phí, hết hạn, khôi phục và cách ly dữ liệu |
| M5b · Chia sẻ và widget | Story Editor cho ảnh/video, widget P1 | So khớp preview với file xuất, không tạo phiên trùng |
| M5c · Kinetra Recap | Nhận diện navy, tổng kết nhiều buổi, hai nguồn nền, xuất trang | Đạt checklist mục 3.8 và kiểm thử riêng tư |
| M6 · Phát hành | Đo pin, GPS, bộ nhớ, quyền riêng tư, beta thực địa và Google Play | Có báo cáo benchmark, không còn lỗi mất phiên hoặc lộ dữ liệu giữa tài khoản |
| Sau V1 | Wear OS, iOS, Apple Watch, Ghost Racing, lập tuyến và video hành trình | Chọn thứ tự theo phản hồi beta và thử nghiệm kỹ thuật |

**Việc làm ngay ở M0.** Tạo một bản Android tối thiểu có Start, Pause, Resume và Finish. Phát lại một tuyến GPS vào Rust, hiển thị quãng đường, lưu SQLite và mở lại kết quả sau khi khởi động lại app. Đây là phép thử xuyên suốt kiến trúc trước khi đầu tư vào UI đầy đủ.

## 8. Checklist nghiệm thu V1

- [ ] Cả ba môn lưu được tuyến và chỉ số khi không có mạng, chưa tải bản đồ và tắt màn hình.
- [ ] Đứng yên, vào hầm, mất GPS, đổi hướng và dừng đèn đỏ không tạo đoạn nhảy bất thường. Pause thủ công không tự Resume.
- [ ] Bị dừng tiến trình rồi mở lại không nhân đôi phiên hoặc cộng quãng đường giả. Kiểm tra thêm trên Xiaomi HyperOS và máy Android cấu hình thấp.
- [ ] Camera không có đường nhập Gallery. Chụp hoặc quay khi đang ghi không làm gián đoạn tracking. Từ chối camera vẫn tập được.
- [ ] Mở lịch có đủ tháng, ngày nhiều buổi, ngày không tập, tháng nhuận và phiên qua nửa đêm. Ảnh, video và điểm đánh dấu khớp đúng hoạt động.
- [ ] Buổi đầu không tải map. Buổi thứ hai hỏi đúng vùng. Từ chối không phát sinh tải. Đồng ý hỗ trợ gián đoạn, thiếu dung lượng và tải tiếp.
- [ ] Kiểm tra tại 71 giờ 59 phút, đúng 72 giờ và khi qua hạn giữa buổi. Free không mở được lịch, camera, media, Share Card, kỷ lục và audio kể cả qua liên kết trực tiếp.
- [ ] Free vẫn ghi GPS, xem danh sách, tuyến và kết quả cơ bản. Nâng cấp mở lại dữ liệu cũ.
- [ ] Mua, hủy gia hạn, hết hạn, khôi phục, đổi máy và mất mạng đều có kịch bản thử. Lifetime không bị xử lý như gói năm.
- [ ] Family cho phép tối đa bốn người tính cả chủ nhóm. Thành viên thứ năm bị từ chối. Rời nhóm không xóa lịch sử cá nhân.
- [ ] Chạy thử thực địa cả ba môn, lưu trace và kết quả theo model máy, phiên bản OS và bản build.

- [ ] Thử Quick Status khi khóa thật, thu gọn/mở rộng, quyền thông báo bị từ chối, ẩn nội dung, GPS yếu, quyền camera bị từ chối và lệnh từ phiên trước. Free vẫn điều khiển tập nhưng không mở được camera.
- [ ] Thử kéo kết quả sát bốn cạnh, scale 40/100/180%, đổi media rồi quay lại, xuất ảnh và video dọc/ngang. Không có độ cao hay tốc độ trong Story.
- [ ] So sánh Compose với HTML ở 360 và 412 dp, sáng/tối, font lớn. Test widget khi đang ghi. Kiểm tra TalkBack và vùng chạm tối thiểu 48 dp cho thao tác chính.
- [ ] Đính kèm báo cáo license, danh sách dependencies, bằng chứng quyền asset và checklist store trước khi phát hành.

- [ ] Đổi và khôi phục avatar, hủy chọn, thử ảnh dọc, đổi tài khoản và mở lại app. Avatar không xuất hiện trong album.
- [ ] Chia sẻ một JPG, một MP4, nhiều ảnh, nhiều video và nhóm hỗn hợp nhiều ngày. Kiểm tra thứ tự, hủy, từ chối quyền, khóa Free, không lộ EXIF GPS và không thay đổi bản gốc.

- [ ] Kinetra có đúng màu navy và logo K ngược ở Home/brand, widget, Quick Status, Story và tổng kết. Kiểm tra tương phản cả hai theme.
- [ ] Tổng kết 0, 1, 5, 12 và 13+ phiên, tuần qua năm, cùng ngày nhiều môn, thiếu GPS. So khớp tổng theo ID và thứ tự trang.
- [ ] Thử cả hai nguồn ảnh, hủy chọn, ảnh ngang/dọc, kéo thả, điều chỉnh cỡ, đổi kỳ, xuất PNG và chia sẻ. Kiểm tra file không lộ GPS trong metadata và album không tăng số tệp sau khi chọn nền.

## 9. Các điểm cần xác nhận trước khi phát hành

| Quyết định còn mở | Phương án đề xuất để phát triển trước |
|---|---|
| Tính lần tập trong vùng | Đếm phiên đã lưu, loại phiên bỏ. Nếu hai buổi cùng ngày vẫn hỏi ở buổi thứ hai. Dùng vùng xuất phát cho tuyến qua nhiều tỉnh |
| Hỏi lại sau khi từ chối | Không tự nhắc mỗi buổi. Cho tải thủ công trong Settings |
| Nhà cung cấp bản đồ | Thử MapLibre với một vùng mẫu, đo dung lượng theo zoom, kiểm tra giấy phép và chi phí trước khi mở rộng |
| Buổi tập qua nửa đêm | Gắn với ngày và múi giờ lúc bắt đầu, không chia đôi hoạt động |
| Trial và quyền khi offline | Lưu quyền đã xác thực trên máy. Chốt thời hạn xác thực lại của subscription và cách nhận diện trial khi cài lại. Không chặn GPS cơ bản |
| Dữ liệu cá nhân và gói Lifetime | Chốt cách xuất dữ liệu, chính sách đổi thành viên và chi phí bản đồ dài hạn trước khi bán |
| Tiến độ | Ước lượng lịch phát hành sau M0–M2 dựa trên benchmark và nguồn lực thực tế |


## 10. Điều kiện phát hành thương mại

- Dự án dự kiến đóng mã nguồn. Kiểm tra tên, logo, nhãn hiệu và application ID trước khi lên store. Chưa xác minh quyền nhãn hiệu Kinetra. Không tự chốt application ID production.
- Lập danh mục dependency trực tiếp và gián tiếp theo phiên bản, gồm crate, AAR, thư viện native, SDK, font, icon, style, dữ liệu bản đồ, codec và hình ảnh. Ghi nguồn, SPDX, copyright, nghĩa vụ và bằng chứng cho phép phân phối.
- Ưu tiên MIT, Apache-2.0, BSD, ISC, Zlib và font OFL có đầy đủ notice. Review riêng MPL, LGPL, GPL, AGPL và ODbL theo cách tích hợp. Không đưa tài nguyên thiếu quyền hoặc giới hạn phi thương mại vào release.
- HTML dùng Be Vietnam Pro, Lucide và ảnh mẫu. Không mặc định chuyển ảnh mẫu, logo concept hoặc tài nguyên tham khảo sang app/store listing. Chuẩn bị THIRD_PARTY_NOTICES, ASSET_REGISTRY, SBOM, kiểm tra cargo-deny, cargo-audit và dependency Gradle trong CI. Chặn release khi còn quyền sử dụng chưa giải quyết.
- Profile → Pháp lý và quyền riêng tư cần có thông tin giấy phép, nguồn bản đồ, chính sách riêng tư, điều khoản và quản lý dữ liệu. Kiểm tra quyền GPS, camera, microphone, xử lý dữ liệu, xóa tài khoản, Data Safety và App Privacy theo tính năng thực.
- Dùng thanh toán sandbox khi phát triển. Xác minh SKU, Family do backend quản lý, điều kiện thu phí và khôi phục giao dịch theo từng store/địa bàn. Kiểm tra lại chính sách hiện hành trước khi gửi duyệt.

### Tài liệu cần kiểm tra khi triển khai

- [Android foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types) · [Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update) · [App widgets](https://developer.android.com/develop/ui/views/appwidgets/overview)
- [Apple ActivityKit](https://developer.apple.com/documentation/activitykit) · [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) · [Google Play Payments](https://support.google.com/googleplay/android-developer/answer/9858738)
- [OSM attribution](https://osmfoundation.org/wiki/Licence/Attribution_Guidelines) · [Tile policy](https://operations.osmfoundation.org/policies/tiles/) · [Geofabrik Việt Nam](https://download.geofabrik.de/asia/vietnam/) · [MapLibre Native licenses](https://github.com/maplibre/maplibre-native/blob/main/LICENSES.core.md)
