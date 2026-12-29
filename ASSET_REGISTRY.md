# Tài nguyên Kinetra

| Tài nguyên | Nguồn | Cách sử dụng | Trạng thái phát hành |
|---|---|---|---|
| Kinetra_Plan.md | Người dùng cung cấp, v1.3 | Đặc tả sản phẩm | Giữ nguyên |
| Kinetra_UI.html | Người dùng cung cấp | Tham khảo bố cục, luồng, màu | Không đóng gói trong APK |
| Kinetra_Brand.html | Người dùng cung cấp | Tham khảo nhận diện | Không đóng gói trong APK |
| Kinetra_Mark.svg | Người dùng cung cấp | Chuyển nguyên hình học sang Android VectorDrawable; bản trắng dùng icon | Chưa xác minh nhãn hiệu/quyền thương mại |
| Kinetra_Wordmark.svg | Người dùng cung cấp | Chuyển đường vector và ellipse, giữ tỷ lệ; không thay bằng font | Chưa xác minh nhãn hiệu/quyền thương mại |
| Be Vietnam Pro 400/500/600/700/800 | TTF nhúng nguyên gốc trong Kinetra_UI.html, có copyright và OFL 1.1 đầy đủ | Typography Compose; giữ nguyên byte font, không sửa tên font | Đóng gói cùng notice trong res/raw/ui_licenses.txt |
| Lucide v0.468.0, 42 icon | Bundle nhúng trong Kinetra_UI.html, có ISC notice đầy đủ | Chuyển hình học sang VectorDrawable, stroke 1.9 theo CSS | Đóng gói cùng notice trong res/raw/ui_licenses.txt |
| Runner, walker, and cyclist icons.png | Người dùng cung cấp và chỉ định đường dẫn 29/12/2026 | PNG RGBA giữ nguyên byte trong drawable-nodpi; chọn 3 panel lúc vẽ, không đổi hình/màu; xem docs/PROFILE_AND_SPORT_ICONS.md | Tài nguyên người dùng, chưa build/nghiệm thu ở cỡ nhỏ |
| Font hệ thống Android | Android | Fallback cho glyph ngoài Be Vietnam Pro | Không phân phối font hệ thống |
| tests/fixtures/running.json | Tạo bằng công thức, tuyến giả lập 360 m | Replay và test host | Ngoài source set release |
| MapLibre Native 13.8.1 | Maven Central, POM BSD-2-Clause | Renderer bản đồ native, mã mới chờ build | Chưa resolve/kiểm thử native SDK mới |
| OpenFreeMap Positron/Dark | Style online chính thức, dữ liệu OpenMapTiles/OSM | Bản đồ đường phố, credit/liên kết trên map | Chưa tải/đóng gói vùng offline |

Không trích ảnh mẫu, bản đồ SVG, âm thanh hoặc video từ HTML vào ứng dụng. Font và icon được nhập bằng `scripts/import-ui-assets.py`, kèm nguyên văn giấy phép tại `licenses/PROTOTYPE_UI_LICENSES.txt` và trong APK. Profile → Giấy phép giao diện đọc notice đã đóng gói.

`UiPreviewActivity` và các số liệu/tuyến dựng để đối chiếu chỉ nằm ở `src/debug`; không đọc/ghi database cá nhân, không có trong release. Màn hình app chính luôn dùng dữ liệu thật.

Ứng dụng hiện dùng ID phát triển `local.kinetra.dev`. Chưa chốt application ID production. Không có SKU, khóa ký production hoặc thao tác thanh toán.
