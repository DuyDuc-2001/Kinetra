# Credit, marker và theme bản đồ — 29/12/2026, sau APK offline/VI/EN

**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Trạng thái: đã sửa nguồn; **chưa compile/build/test**. APK hiện có chưa chứa sửa này hoặc sửa footer media trước đó.

## Nguyên nhân

- Live dùng dòng credit Compose thu sau 5 giây cùng icon attribution mặc định của SDK ở góc trái. Snapshot lưu lại dùng `withAttribution(true)` nên credit đã in thành pixel trong JPEG; ẩn dòng ở Live không đổi được ảnh này.
- RoutePreviewStore luôn chụp Positron và cache theo mỗi session, không có khóa theme; đổi dark chỉ đổi khung/card, không đổi bản đồ trắng trong ảnh.
- Pin ảnh/video vẽ icon camera sau marker cuối tuyến. Khi chụp ngay tại điểm cuối/đứng yên, camera che marker GPS và trông như vị trí hoạt động dùng camera.

## Sửa nguồn

- MapAttributionControl dùng chung: chỉ ⓘ trong vùng chạm 48 dp, góc dưới phải; bấm mở dialog gồm © OpenStreetMap contributors / ODbL, © OpenMapTiles, OpenFreeMap và các liên kết nguồn/giấy phép. Bỏ dòng credit trải dài và native attribution icon ở góc trái trong Live/offline picker; giữ nguồn trong control riêng. Snapshot mới không in credit vào JPEG mà dùng control ở UI. Không sửa attribution trong ảnh/video người dùng cung cấp.
- KinetraTheme cung cấp dark flag tường minh cho map, thay suy luận theo kênh màu background. Live/offline picker chọn style sáng/tối; RoutePreviewStore tạo **hai** snapshot tối đa 768×432 ở Finish, lần lượt, mỗi style có timeout 12 giây. Không tạo MapView hoặc tải lại khi xem lịch sử.
- File/cache v2 có session hash + light/dark, sidecar chứa format/theme và bounds tương ứng. UI chỉ đọc đúng variant và metadata v2; không lóe ảnh sáng cũ khi chuyển tối. Cache RAM vẫn 4 MiB chung, thời gian/chi phí snapshot tối đa tăng thành hai lượt có giới hạn khi Finish.
- Ảnh legacy có credit in sẵn hoặc thiếu variant không được dùng nhầm theme. Giữ file cũ, không sửa/xóa dữ liệu; hiển thị tuyến GPS cục bộ trên nền theo theme. Chưa tái tạo basemap cho lịch sử cũ; không lén tải map khi mở lại buổi tập.
- SavedRoutePreview nhận sport thật từ Home/Detail. Badge vị trí GPS cuối dùng Running/Walking/Cycling và dùng cùng phép chiếu với ảnh tuyến. Pin camera chỉ là media có tọa độ và cách badge cuối ít nhất 44 dp, không đè lên vị trí GPS; ảnh/video ở vị trí trùng vẫn xem trong album/gallery.
- Màu chữ nhãn chờ tuyến ở Live đặt rõ onSurface để không đen trên dark Surface.

## Kiểm tra

- Kotlin PSI 49 file / 0 parse errors; diff check, XML, EN/VI 411 mục khớp và tham chiếu string hợp lệ. Không phân giải kiểu/compile.
- Thêm 3 ca geometry/cache và 4 ca UI: tách theme, pin media không che endpoint, phép chiếu dùng chung, credit chỉ mở qua ⓘ và marker đủ ba môn. **Chưa chạy**.
- Cần nghiệm thu sau build: dark/light theo hệ thống và chọn trong app; Live/cached/offline; hai snapshot Finish; mất mạng trong lúc chụp variant thứ hai; buổi legacy fallback; photo trùng GPS; credit dialog/link và font lớn.

Nguồn đã đọc khi rà credit: https://osmfoundation.org/wiki/Licence/Attribution_Guidelines và https://openfreemap.org/quick_start/ . Không tuyên bố đã hoàn tất review pháp lý/thương mại của toàn bộ app.
