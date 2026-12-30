# Sửa footer ảnh/video bị cắt — 29/12/2026, sau APK offline/VI/EN

**Cập nhật build theo yêu cầu mới nhất:** toàn bộ mã sửa đã compile/build debug thành công (16 giây), signature/zipalign đạt. APK ở `android/app/build/outputs/apk/debug/app-debug.apk`. **Chưa chạy test/lint hoặc nghiệm thu thiết bị**. Các ghi chú “chưa compile/build” bên dưới ghi lại thời điểm trước build này. Xem [BUILD_REPORT.md](BUILD_REPORT.md).

Người dùng xác nhận trên điện thoại: màn Photo vẫn đẩy hàng Previous / Add results / Next xuống dưới thanh điều hướng hệ thống. APK `Kinetra-debug-20261229-offline-VI-EN.apk` đã build trước sửa này, **chưa chứa bản sửa mới**.

## Nguyên nhân và thay đổi

- Đã đọc bytecode trực tiếp của AAR Compose UI Android **1.7.6** đang cache: `DialogLayout.internalOnMeasure` khi `usePlatformDefaultWidth=false` bỏ giới hạn window nhận từ parent, đo bằng `Configuration.screenWidthDp/screenHeightDp`; `internalOnLayout` tiếp tục set window bằng kích thước con. Vì vậy chỉ thêm navigationBarsPadding vào Column bên trong chưa xử lý được đường đo dialog này.
- Thêm MediaSheetDialog dùng native window constraints (`usePlatformDefaultWidth=true`) rồi chủ động đặt window MATCH_PARENT hai chiều; `decorFitsSystemWindows=false`. Không để đường đo toàn chiều rộng cũ ghi đè height bằng screenHeightDp. Giữ secure policy/Back/Close như trước, không thay dữ liệu media.
- MediaSheetFrame chừa `WindowInsets.safeDrawing` ở khung ngoài, sau đó căn sheet 90% vào vùng thật còn dùng được. Cùng khung cho album và viewer, không cộng navigation padding lặp ở Column con.
- MediaViewerLayout tách header và footer cố định khỏi vùng media/metadata cuộn. Ảnh/video Fit trong khung cao tối đa **390 dp** theo `.land` của HTML; khung thấp dùng 85% vùng nội dung còn lại. Metadata/cảnh báo dài cuộn trong phần giữa, không đẩy footer xuống ngoài sheet.
- Title có weight để chừa chỗ Close khi chữ lớn. Grid album có weight và padding cuối, không vượt chiều cao còn lại sau header. Giữ bo góc, khoảng cách, màu, nút chèn kết quả, điều hướng media và player.
- Debug UiPreviewActivity khởi tạo tài nguyên ngôn ngữ trước khi render để các fixture/test dùng Application rỗng vẫn đọc nhãn được.

## Kiểm tra và trạng thái

- Kotlin PSI: **47 file, 0 parse errors**, không phân giải kiểu/compile.
- `git diff --check` đạt; đối chiếu chữ ký DialogProperties/DialogWindowProvider và đường đo nêu trên trong AAR cục bộ. Nguồn về xử lý insets: https://developer.android.com/develop/ui/compose/system/insets-ui .
- Thêm 3 ca UI hồi quy trong `src/testDebug/.../MediaViewerLayoutTest.kt`: portrait + gesture bar; cửa sổ thấp/chữ English 2× + navigation ba nút; cửa sổ ngang thấp + side inset. Kiểm tra footer nằm ngoài system bar, nút còn nhìn thấy khi cuộn metadata. **Chưa chạy**.
- **Chưa compile/build APK sau sửa; chưa nghiệm thu trên điện thoại người dùng.** Chờ yêu cầu build chung. Khi có APK mới, cần thử đúng ảnh/video dọc, Photo từ marker/album, cử chỉ/ba nút, xoay ngang, Việt/Anh và chữ lớn trên máy gặp lỗi.

## Screen capture — source review 30/12/2026

Theo yêu cầu toàn app chụp/quay màn hình được, đã bỏ `FLAG_SECURE` ở ShareStudioActivity và ExportActivity (hai chỗ còn lại). MediaSheetDialog tiếp tục SecureOff, Main/Camera không bật secure flags; không có callback tự che nội dung khi ghi màn hình. Video review sau Camera và album viewer dùng `media_video_player.xml` với `texture_view`, `fit`, controller bật, cùng hướng render embedded như Story, MapLibre texture mode và CameraX COMPATIBLE preview đã có. Không thay quyền đọc media, trial hoặc xuất/chia sẻ.

Đối chiếu [FLAG_SECURE](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_SECURE) và [Media3 surface types](https://developer.android.com/media/media3/ui/surface). TextureView phù hợp clipping trong Compose; cần đo playback/FPS/pin vì SurfaceView thường tiết kiệm hơn. Kiểm tra source/PSI/XML/reference và diff; chưa compile/SDK/device, không build APK. Chưa xác nhận screenshot/screen recording trên máy thật hoặc cửa sổ của hệ thống/nhà cung cấp ngoài Kinetra. T13 vẫn CODE_READY trong execution plan.
