# Kinetra — kế hoạch thực thi và nghiệm thu

**Phiên bản 3 · cập nhật 30/12/2026 · baseline source `b51a3fd`**

Đây là backlog và quy trình làm việc chính cho các lượt tiếp theo. Thứ tự phát hành do user chốt ngày 30/12/2026: **(1) Android phone trên Google Play, (2) wearable, (3) iPhone và Apple Watch**. Mỗi giai đoạn có cổng nghiệm thu riêng; việc dùng chung Rust không tự tạo đồng bộ dữ liệu.

## 0. Bảng công việc và điều kiện release

**Trạng thái hiện tại: G1 NOT_READY; G2/G3 chưa bắt đầu — chưa đủ điều kiện phát hành Google Play.**

Đây là backlog duy nhất. Checklist T01–T22 theo dõi toàn bộ lộ trình; cổng G1/G2/G3 ở mục 0.3 xác định điều kiện phát hành của từng phiên bản. Task của giai đoạn sau vẫn mở, nhưng không chặn phiên bản Android phone khi G1 đã đạt. Một task chỉ được tick DONE khi đủ tiêu chí tương ứng; bằng chứng của mỗi bản phát hành gắn với source/artifact cụ thể.

### 0.1 Những gì đã làm được

Bảng này ghi phần đã có source hoặc bằng chứng cục bộ. Nó **không** thay thế checkbox nghiệm thu ở mục 0.2.

| Đã làm | Bằng chứng / giới hạn hiện tại | Task nghiệm thu |
|---|---|---|
| Lõi Rust ghi buổi tập, GPS/metrics/split, lưu SQLite và recovery | Có host tests; chưa đủ trace thực địa/Android ABI cho source mới | T01, T14 |
| Tổng hợp Home/Thống kê/Calendar/widget và quy tắc timezone chung trong Rust | Có API/model và test analytics; Android nối API compile trong APK 30/12, chưa nghiệm thu device | T01, T05, T13 |
| Camera/video, Calendar Tuần/Tháng có lựa chọn, album, Story/Share/Recap/widget | Có source; tuần dùng ô ảnh 2 cột/thumbnail rõ hơn, 6 geometry tests pass; phải chạy lại toàn luồng trên Android mới | T13 |
| Map online/sáng-tối, preview GPS, ảnh tuyến lưu và quản lý vùng offline nhỏ; Fused Location + GPS dự phòng, marker/camera tween | Có source; 12 policy tests cục bộ; compile APK 30/12 pass, chưa test SDK/device và nghiệm thu native offline/định vị thực địa | T13–T15 |
| VI/EN, avatar/tên, một nút Start, giọng nói, native notification và hồ sơ chỉ số cơ thể | APK15:54 compile pass; 14 Android/JVM tests pass (body form3,notification11); hồ sơ đủ4mục/skip, calo chốt cân nặng; còn onboarding/locale/IME/lock screen trên thiết bị | T13 |
| Google/Facebook sign-in/link/re-auth, namespace account, guest adoption và chuyển tiến trình | Có source; 5 routing tests đã viết nhưng chưa chạy; chưa login thật | T01, T10, T12 |
| Trial server và authoritative trial trong Rust | Có test; identity thật và reinstall/cross-device chưa nghiệm thu | T03, T10, T11 |
| Play Billing cho 5 SKU, verify/ack/restore, đổi gói và xử lý payment states | Có source/test backend; chưa sandbox thực hoặc cấu hình Play | T10, T11 |
| Family 4 người, lời mời/rời/giải thể và account deletion/retry/fence | Có source/test; mất response xóa và cleanup client còn phải giải quyết/kiểm chứng end-to-end | T12 |
| Test cục bộ | 65 Rust workspace tests (lượt body/media mới); 36 backend tests ở chế độ double và 37/37 khi chạy Firestore emulator. Auth/Play là mock | T01, T10–T15; không phải chứng cứ SDK thật |
| Inventory và privacy/terms bản nháp | Có danh mục source/lockfile và draft VI/EN; chưa resolve/duyệt release | T18 |
| README giới thiệu sản phẩm; hướng dẫn kỹ thuật và bản lưu riêng | Đã kiểm tra link/ảnh, có trong commit `5d67d3d` | T21 DONE |
| Backlog/cách làm/tiêu chí nghiệm thu | File này + AGENTS.md; phải tiếp tục cập nhật mỗi lượt | T20 đang BLOCKED |

Chưa có: workout sync/outbox/inbox/conflict engine, canonical identity xuyên thiết bị, client iOS/wearable đã kiểm thử, StoreKit hoặc dịch vụ thương mại production đã nghiệm thu. `syncAccount` không phải sync nhật ký. G1 phải mô tả nhật ký là **lưu trên điện thoại**, không quảng bá chuyển lịch sử sang máy khác hay đồng hồ.

### 0.2 Checklist nghiệm thu — chỉ tick khi DONE

Cột “đã có” mô tả tiến độ, cột “còn thiếu” là phần phải hoàn thành. Các tiêu chí chi tiết ở mục 5 vẫn bắt buộc.

| Xong | ID | Công việc | Trạng thái | Đã có / còn thiếu trước DONE |
|---|---|---|---|---|
| [ ] | T01 | Baseline Android | IN_PROGRESS | APK debug build/test/lint pass; user xác nhận VI→EN hết nháy và trace không relaunch. Còn nâng cấp diary legacy, account namespace/switch và device regression |
| [ ] | T02 | Contract core/đa nền tảng | IN_PROGRESS | Có draft mapping/đơn vị/ranh giới ở `docs/CORE_CONTRACT.md`; D03 và payload typed/cross-client còn mở |
| [ ] | T03 | Canonical identity/migration | IN_PROGRESS | Đã kiểm kê `local-owner`/namespace và phác thảo migration; chưa chọn owner ID hoặc đổi dữ liệu thật |
| [ ] | T04 | Wire models/versioning | IN_PROGRESS | Rust envelope v1 + fixture và test; còn typed payload, backend/Kotlin/Swift conformance và protocol thực |
| [ ] | T05 | Nghiệp vụ dùng chung Rust | IN_PROGRESS | Analytics/Calendar + policy offer offline qua FFI; còn rà logic trùng và hồi quy adapter |
| [ ] | T06 | Outbox/inbox offline | TODO | Chưa có engine bền vững/dedupe/ack/cursor/replay |
| [ ] | T07 | Backend sync nhật ký | TODO | Backend commerce đã có; chưa API sync/paging/owner rules/hội tụ hai client |
| [ ] | T08 | Media sync có lựa chọn | TODO | Media local đã có; còn chốt phạm vi/quota và resume/consent/cloud blob lifecycle |
| [ ] | T09 | Conflict/xóa đa thiết bị | TODO | Chưa quy tắc conflict/tombstone/watermark/full-resync được kiểm thử |
| [ ] | T10 | Cấu hình dịch vụ thật | BLOCKED | Chờ tài khoản, cấu hình, quyền từ chủ app; chưa test provider/store thật |
| [ ] | T11 | Trial/billing/quyền | CODE_READY | Source/backend tests; còn sandbox 5 gói, vòng đời và quyền đa client |
| [ ] | T12 | Account/Family/deletion | CODE_READY | Source/emulator tests; còn namespace/SDK/process/deletion end-to-end và chính sách Lifetime |
| [ ] | T13 | UI/toàn bộ luồng Android | IN_PROGRESS | Pixel 9a: user xác nhận VI→EN hết nháy; trace first switch không relaunch. Còn hồi quy UI/IME/media/notification và các luồng khác |
| [ ] | T14 | GPS/recovery thực địa | IN_PROGRESS | Fused/GPS fallback và hiển thị mượt có source; 12 policy tests + 23 session tests pass, APK compile pass; còn SDK định vị, trace 3 môn và đo thực địa |
| [ ] | T15 | Offline map | CODE_READY | Vùng nhỏ có source; còn airplane mode/resume/quota/native namespace trên thiết bị |
| [ ] | T16 | Wearable vertical slice | TODO | Chưa chọn/kiểm thử client đồng hồ thật và session ownership giữa thiết bị |
| [ ] | T17 | iOS/Swift/StoreKit | TODO | Chưa Swift bindings/client/Xcode/device/store adapter được nghiệm thu |
| [ ] | T18 | Privacy/Lifetime/licenses | CODE_READY | Draft/source inventory có; còn quyết định chủ app, URL và SBOM/notices đã duyệt |
| [ ] | T19 | Benchmark/vận hành | TODO | Còn đo Android, giám sát/cost/backup/runbook và kiểm chứng production thích hợp |
| [ ] | T20 | Release theo G1/G2/G3 | BLOCKED | G1 chưa đủ nghiệm thu, AAB release/Play Console; G2/G3 chưa tới cổng |
| [x] | T21 | README/tài liệu phát triển | DONE | Đã tách trang sản phẩm và kỹ thuật; kiểm tra links/assets, commit `5d67d3d` |
| [ ] | T22 | Apple Watch client | TODO | Chưa có watchOS app, đồng bộ/điều khiển phiên và kiểm thử watch thật |

**Tổng tại 30/12/2026:** 1 DONE, 6 CODE_READY, 2 IN_PROGRESS, 11 TODO, 2 BLOCKED. Đây là số task đã nghiệm thu, **không phải phần trăm code đã triển khai**.

### 0.3 Ba cổng phát hành

| Cổng | Người dùng nhận được | Task cần nghiệm thu trước cổng | Chưa nằm trong cổng |
|---|---|---|---|
| **G1 — Android phone trên Google Play** | Ghi ba môn, nhật ký/media, bản đồ offline, tài khoản/Trial/Premium/Family trên điện thoại Android theo phạm vi V1 đã chốt | T01, T10–T15, T18–T21 trong phạm vi Android/Play; kiểm tra nghiệp vụ T05 đang dùng trên Android | Wearable, iPhone, Apple Watch, chuyển nhật ký đa thiết bị; T02–T04, T06–T09, T16–T17, T22 tiếp tục mở |
| **G2 — wearable** | Bản cập nhật Android phone và client wearable thuộc hệ đã chọn ở D01; điều khiển phone hoặc ghi độc lập đúng chế độ đã chốt | G1 còn hợp lệ; T02–T05, T16 và T18–T20 cập nhật. Nếu đồng hồ ghi offline độc lập, thêm T06–T07/T09; T08 theo D02 | iPhone/Apple Watch; không tuyên bố hỗ trợ mọi hãng đồng hồ hoặc sync ở chế độ chỉ điều khiển |
| **G3 — iPhone + Apple Watch** | Client iPhone và Apple Watch dùng cùng account/contract, ghi offline, đồng bộ và quyền mua qua store tương ứng | G2 còn hợp lệ; T06–T07/T09, T17, T22, conformance Android–iOS–watch, T08 nếu D02 chọn media cloud, T11–T12/T18–T20 nghiệm thu lại cho Apple | Không quảng bá thiết bị/OS chưa test |

**G1, phát hành Google Play:**

- [ ] Chốt hành vi Android phone theo V1, đặc biệt dữ liệu nhật ký chỉ lưu trên máy và điều gì xảy ra khi gỡ app/đổi máy; không hứa sync. Các quy tắc Trial/Family/Premium hiện có vẫn phải chạy thật trước khi bán (T11–T12).
- [ ] T01/T13–T15: build và test bản tích lũy khi user yêu cầu; thử cài mới/nâng cấp, GPS/khôi phục/khóa màn hình, camera/media/share, offline map, hai ngôn ngữ, tiếp cận và ba môn trên thiết bị. Không còn lỗi P0/P1 mất phiên/dữ liệu/lộ account.
- [ ] T10–T12: chốt production application ID thay `local.kinetra.dev`; cấu hình **Firebase Authentication với Google và Facebook Login (Meta)**, App Check/Firestore/Functions, Play Console/5 SKU/RTDN và quyền vận hành. Chạy sign-in/link/reauth, trial, sandbox purchase/restore, Family và xóa account end-to-end. Bất kỳ tính năng nào không đạt phải có quyết định đổi phạm vi rõ và bị gỡ khỏi build/listing, không để nút hỏng.
- [ ] T18/T19: privacy/terms/support/account-deletion URL, Data safety, khai báo quyền vị trí/foreground service và nội dung store khớp hành vi; license/SBOM/asset review, benchmark Android, monitoring/backup/runbook backend. Rà yêu cầu Play tại ngày nộp.
- [ ] T20: khi user yêu cầu build chung, tạo **release AAB** có versionCode/signing quản lý an toàn, test qua Play internal/closed track và xử lý báo lỗi. Nếu là tài khoản Play cá nhân tạo sau 13/11/2023, hiện cần ít nhất 12 tester tham gia closed test liên tục 14 ngày rồi xin production access; kiểm tra điều kiện đúng cho tài khoản thực tế. Ghi SHA/source/version/app ID và duyệt bản phát hành. APK debug hiện có không phải artifact Play. Chỉ ghi G1 READY khi mọi ô G1 đạt; chỉ ghi G1 LIVE sau khi Play duyệt và người dùng thực sự tải được.

**Thứ tự làm việc G1 (cùng task ID ở mục 0.2, không tạo backlog khác):**

| Bước | Task | Việc còn làm / bằng chứng cần có |
|---|---|---|
| 1 | T01, T05 | Rà tích hợp nguồn mới, ABI/UniFFI, manifest, routing và quy tắc Rust/Kotlin đang dùng; test nâng cấp DB cũ, cách ly account. Build/test Android chỉ khi user yêu cầu build tích lũy; glyph navigation sau APK 15:54 vẫn chưa compile. |
| 2 | T13 | Hồi quy trên phone: onboarding/chỉ số cơ thể, VI/EN, camera/video/gallery, Calendar Tuần/Tháng, Story/Share/Recap/widget, notification/lock screen, font lớn/TalkBack và quyền bị từ chối. |
| 3 | T14 | Trace thực địa chạy/đi/đạp; GPS yếu/mất rồi phục hồi, Pause/Resume/Finish, tắt màn hình, kill/reboot, lệnh thông báo cũ, độ chính xác/pin. Không mất hoặc nhân đôi buổi. |
| 4 | T15 | Tải/xóa/tiếp tục vùng offline, quota và attribution; bật airplane mode vẫn xem vùng đã tải, GPS tiếp tục ghi. Chốt chỉ quảng bá vùng nhỏ đã nghiệm thu, không gọi là gói cả tỉnh. |
| 5 | T10 — Firebase Authentication | Chủ app chốt production package và Firebase project; bật Google và Facebook sign-in trong Firebase Authentication. Đăng ký Android app cùng SHA của key debug/release/Play App Signing, web OAuth client ID; cấu hình Meta App ID, key hash và OAuth redirect cho Facebook. Nối App Check, kiểm thử đăng nhập/link/reauth bằng tài khoản thật. Source SDK đã có, cấu hình/dịch vụ thật đang BLOCKED. |
| 6 | T10 — Play/backend | Chốt Play Console, 5 sản phẩm, Firebase Functions/Firestore, App Check, Android Publisher, RTDN, quyền tối thiểu và ngân sách; kiểm tra cấu hình release và giao dịch sandbox. Đang BLOCKED vì thiếu quyền/cấu hình chủ app. |
| 7 | T11 | Thử Trial 72 giờ và 5 SKU trong Play sandbox: pending, xác minh, acknowledge, restore, hủy/gia hạn/hết hạn/refund, đổi gói, offline lease; không cấp quyền sai. |
| 8 | T12 | Thử đăng nhập/link/switch/guest adoption, Family tối đa 4 và xóa tài khoản; xử lý response xóa bị mất, dọn dữ liệu đúng owner, chốt quyền Lifetime sau xóa. |
| 9 | T18 | Chốt privacy/terms/support/xóa tài khoản qua URL ngoài app, Data safety/quyền vị trí; rà license, logo, bản đồ, SBOM, nội dung listing và giới hạn nhật ký chỉ lưu trên phone. Cần chủ app duyệt thông tin pháp lý. |
| 10 | T19 | Đo startup/UI/GPS/pin/bộ nhớ/dung lượng trên release candidate; backend có log an toàn, alert, quota/chi phí, backup/restore và runbook. |
| 11 | T20 | Chốt app ID, signing/version, tạo AAB release theo yêu cầu, chạy internal/closed beta, sửa lỗi, xin production access nếu áp dụng, duyệt và gửi Play; xác nhận người dùng tải được mới đánh G1 LIVE. |

T21 đã DONE. Các bước 1–4 và phần tài liệu/kiểm tra tĩnh của bước 9 có thể tiếp tục khi chưa có tài khoản dịch vụ; bước 5–6 cần chủ app cung cấp quyền/cấu hình, bước 7–8 cần sandbox/dịch vụ thật, bước 11 cần yêu cầu build và duyệt phát hành. Không đánh DONE chỉ từ source hoặc test host.

**G2, wearable:**

- [ ] D01 chốt hệ đồng hồ đầu tiên, thiết bị thử và **một trong hai phạm vi**: đồng hồ điều khiển phiên đang ghi trên Android phone, hoặc đồng hồ tự ghi/lưu phiên khi tách phone. G1 tiếp tục được hỗ trợ. T02–T05 chốt contract/identity/protocol và migration cần thiết từ dữ liệu phone G1.
- [ ] Nếu chọn **điều khiển phone**, T16 phải kiểm chứng lệnh/snapshot có session ID, idempotency, ngắt kết nối và quyền owner; điện thoại vẫn là nguồn GPS/lưu dữ liệu. Không quảng bá ghi độc lập hay chuyển nhật ký. Nếu chọn **ghi độc lập**, T06–T07/T09 phải hoàn tất outbox/inbox, backend sync nhật ký, conflict/tombstone và phân quyền; hai client ghi offline rồi kết nối lại phải hội tụ, không trộn GPS/nhân đôi phiên/lộ dữ liệu Family. T08 theo D02; không chọn media cloud thì media vẫn local.
- [ ] T16 test phone–watch thật theo chế độ đã chốt: Start/Pause/Resume/Finish, ngắt kết nối, reboot, quyền sở hữu một phiên, pin và thông báo. T18–T20 cập nhật disclosure/store listing, benchmark và phát hành bản wearable sau beta; G2 LIVE khi tải/cài được trên thiết bị đã công bố.

**G3, iPhone và Apple Watch:**

- [ ] T06–T07/T09 hoàn tất sync nhật ký đa thiết bị nếu G2 chỉ có đồng hồ điều khiển phone; test Android–iPhone cùng account ghi offline rồi hội tụ sau reconnect. D05/D08 bảo đảm Mac/Xcode, thiết bị, Apple Developer và quyền ký/phát hành. T17 làm Swift bindings, app iPhone, location/background, camera/media/map, account, migration, UI và StoreKit; test cùng fixtures và đồng bộ thật với Android.
- [ ] T22 làm watchOS client theo cùng quy tắc một owner/phiên, lệnh idempotent, offline và kết nối lại; test iPhone–Apple Watch thật, đồng thời bảo đảm dữ liệu Android–iOS không lẫn hoặc nhân đôi.
- [ ] T11–T12/T18–T20 nghiệm thu lại Apple sign-in/store entitlement, Family/Trial/deletion, App Privacy, quyền, license, hiệu năng và App Store review. G3 LIVE khi iPhone và Apple Watch đều được phát hành trên cửa hàng tương ứng và cài được trên thiết bị đã nghiệm thu.

T20 lưu một biên bản release riêng cho G1/G2/G3. Task có phạm vi rộng hơn một giai đoạn chỉ chuyển DONE khi toàn bộ tiêu chí chi tiết của task đạt; việc một giai đoạn qua cổng không tự tick task ở giai đoạn sau. Nếu source/cấu hình thay đổi làm bằng chứng cũ hết hiệu lực, mở lại phần cổng liên quan. Build/upload/publish luôn theo quyền user cấp, không thực hiện chỉ vì checklist đạt.

Nguồn yêu cầu Play đã đối chiếu ngày 30/12/2026: [Android App Bundle](https://developer.android.com/guide/app-bundle), [target API](https://support.google.com/googleplay/android-developer/answer/11926878), [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756), [App content/privacy](https://support.google.com/googleplay/android-developer/answer/9859455), [account deletion](https://support.google.com/googleplay/android-developer/answer/10144311), [location permission](https://support.google.com/googleplay/android-developer/answer/9799150) và [closed testing cho một số tài khoản cá nhân mới](https://support.google.com/googleplay/android-developer/answer/14151465). Quy định có thể đổi; kiểm tra lại trong Play Console trước khi nộp. Android phone hiện `targetSdk = 36`, nhưng `applicationId = local.kinetra.dev` và release chưa có signing production.

## 1. Quy tắc bắt buộc khi làm việc

1. Đầu mỗi lượt đọc `AGENTS.md`, file này, task đang làm và kiểm tra `git status`. Đối chiếu source/test thực tế trước khi đánh dấu trạng thái.
2. Thứ tự ưu tiên chỉ dẫn: yêu cầu mới nhất của user → `AGENTS.md` → file thực thi này → đặc tả sản phẩm `Kinetra_Plan.md` và HTML/tài nguyên gốc. Nếu user đổi phạm vi, ghi thay đổi vào file này; không sửa âm thầm tài nguyên gốc.
3. `Kinetra_Plan.md` tiếp tục quy định sản phẩm; `Kinetra_UI.html` là mẫu để đối chiếu UI native, không phải runtime WebView. Các quy tắc user đã chốt sau bản mẫu nằm ở mục 2.
4. Chỉ thay source và ghi bằng chứng trong đợt review. **Không chạy Gradle build/assemble/package hoặc build APK/AAB cho từng fix.** Chờ user yêu cầu build chung. Static checks, test Rust/backend cục bộ và emulator backend được phép; không gọi host test là đã nghiệm thu Android.
5. Không tự tạo/bật billing dự án, deploy, publish store, thực hiện giao dịch thật hoặc sửa production data. Chỉ làm khi user đã cấp quyền rõ cho hành động đó. Cấu hình Firebase/Meta/Play Console hiện đang để sau.
6. Không commit/push chỉ vì task đổi thành DONE; thực hiện khi user yêu cầu. Không gộp/xóa thay đổi có sẵn của user. Không đưa secret, signing key, config thực, binary hoặc cache kiểm thử vào Git.
7. Làm task đủ nhỏ để review, giữ khả năng mở dữ liệu cũ. Mọi migration phải có test nâng cấp từ baseline, kết quả khi lỗi giữa chừng và quy tắc không làm mất dữ liệu.
8. Không mở rộng sang tính năng ngoài plan chỉ để tăng số dòng Rust. Nghiệp vụ/thuật toán/model dùng chung nằm ở Rust; UI, quyền, phần cứng và SDK store/identity nằm ở adapter nền tảng. Logic xác minh phía server vẫn phải nằm ở server.
9. Sau mỗi lượt cập nhật task, bằng chứng, phần chưa chạy, blocker và task tiếp theo ngay trong file này. `docs/PENDING_CHANGES.md` chỉ là ghi chú chi tiết, không là backlog cạnh tranh.
10. Khi task bị chặn, ghi lý do cụ thể và tiếp tục task độc lập. Không coi thiếu cấu hình dịch vụ là lý do dừng thiết kế/test thuần cục bộ; cũng không mô phỏng thành công để che blocker.

### Định nghĩa trạng thái

| Trạng thái | Nghĩa |
|---|---|
| TODO | Chưa triển khai hoặc chưa kiểm tra đủ baseline để nhận làm. |
| IN_PROGRESS | Đang làm, ghi rõ phần đã có và bước tiếp theo. |
| CODE_READY | Có source, kiểm tra cục bộ phù hợp đã chạy; còn thiếu compile/integration/device/service được nêu rõ. **Chưa phải xong tính năng.** |
| BLOCKED | Chặn bởi quyết định, cấu hình, quyền, thiết bị hoặc môi trường cụ thể. Ghi phần còn có thể tự làm. |
| DONE | Tất cả tiêu chí nghiệm thu của task đã đạt, có bằng chứng gắn phiên bản source/build; không còn bước bắt buộc bị skip. |

Task có code nhưng thiếu kiểm thử bắt buộc giữ CODE_READY, không dùng số test host để thay thế test SDK/thiết bị. Tài liệu review cũ không tự trở thành bằng chứng cho commit mới đã thay hành vi.

## 2. Các quy tắc sản phẩm đã chốt

- Ba môn: chạy bộ, đi bộ, đạp xe. Ghi GPS/SQLite và chỉ số cơ bản không phụ thuộc Internet, đăng nhập, bản đồ hoặc xác minh thanh toán.
- **Chỉ user được Pause/Resume/Finish.** GPS/mạng yếu chỉ cảnh báo và cập nhật lại khi phục hồi. Không dừng tracking vì sync timeout, token refresh hoặc mất kết nối đồng hồ.
- Giữ một nơi quyết định trạng thái phiên. Không bật GPS thứ hai chỉ để vẽ map, thông báo hay widget.
- Calendar có lựa chọn **Tuần / Tháng**, ghi nhớ theo account trên thiết bị; mặc định Tuần cho lần đầu. Tuần T2–CN có ô ảnh lớn 2 cột; tháng giữ tổng quan. Đổi chế độ giữ ngày chọn; tổng kết/recap theo kỳ đang xem. Đây là thay đổi user chốt 30/12 so với lịch chỉ tháng trong HTML, giữ tài nguyên gốc.
- GPS preview có ở màn chuẩn bị. Nút Start lớn bắt đầu buổi; nút giữa thanh điều hướng chỉ điều hướng. Ripple/vùng chạm theo hình nút.
- Thông báo buổi tập luôn cung cấp đầy đủ chỉ số, bỏ tùy chọn riêng tư/nhánh che chỉ số. Hiển thị trên lock screen vẫn tuân theo quyền và cài đặt Android/OEM, không né channel user đã tắt. Review HTML trước khi triển khai notification layout native mới. Yêu cầu user 30/12/2026.
- Các màn/cửa sổ do Kinetra sở hữu cho phép chụp/quay màn hình; không bật `FLAG_SECURE`/SecureOn hoặc tự che nội dung khi phát hiện ghi màn hình. Quy tắc user chốt 30/12; không điều khiển cửa sổ hệ thống/Google/Facebook/Play hay chính sách quản trị thiết bị ngoài app.
- Bản đồ theo theme, attribution qua ⓘ với nội dung truy cập được; không xóa nghĩa vụ attribution. Phiên đã lưu dùng ảnh chụp đoạn tuyến, không tải renderer online khi duyệt lịch sử.
- Cá nhân: ngôn ngữ là nút VI/EN cạnh icon đổi giao diện ở header; picker chỉ Việt/English, chọn theo effective locale, không có hint “Áp dụng…” hoặc option Hệ thống. Ngôn ngữ/theme mặc định tiếp tục theo máy khi chưa có override; UI đổi theme chỉ dùng icon sáng/tối, bỏ phần Thiết lập trùng. Tùy chọn thông báo riêng tư đã bị user yêu cầu bỏ trong review thông báo tiếp theo. Yêu cầu user 30/12/2026.
- Google/Facebook; không số điện thoại/SMS OTP. Nhật ký khách tiếp tục dùng được.
- Family tối đa bốn người gồm chủ nhóm; chỉ chia sẻ quyền Premium, không chia sẻ nhật ký/ảnh/vị trí cá nhân.
- Trial 72 giờ từ buổi tập đầu tiên được ghi nhận, không yêu cầu thẻ/không tự thu tiền. Cho hoàn tất phiên đã được cấp quyền khi trial hết giữa buổi.
- Giữ tên, logo, icon thể thao do user cung cấp, mẫu HTML và các bản dịch VI/EN. Không sửa chi tiết bộ icon gốc.
- V1 ban đầu không thu thập nhịp tim/SpO₂/cân nặng/VO₂ Max theo plan gốc. Wearable contract có thể mở rộng sau, nhưng không tự thêm thu thập chỉ số cơ thể khi chưa đổi phạm vi.

## 3. Baseline đã biết và giới hạn

| Phần | Bằng chứng hiện có | Không được suy diễn |
|---|---|---|
| Rust core/analytics/calendar/trial | 55 host tests pass; xem `docs/RUST_ANALYTICS.md`, `docs/COMMERCE_REVIEW.md` | Chưa đo UI/pin hay kiểm chứng ABI trên iOS/watch. |
| Commerce backend | 36 test local pass + 1 rules check skip ở chế độ mock; 37/37 pass trên Firestore emulator 1.19.8/JDK 17 | Auth Admin/Play dùng mock; chưa phải login/thanh toán/deploy thật. Cần lặp trên runtime CI hiện hành. |
| Android account/billing/UI mới | APK debug 30/12 compile/packaging pass, hash ở BUILD_REPORT; đã viết 5 routing tests | Chưa chạy Kotlin/Compose/routing tests hoặc nghiệm thu SDK/device thật. |
| Android bàn giao mới nhất | APK debug 30/12 gồm working tree trên baseline `6939f62`; SHA-256 `fa035a28eb10cd5ceefe58ec27a48475261ae24609cc98be1fdf434a35b8e8b0` | Chưa cài/test thiết bị; kết quả thử APK 29/12 không thay nghiệm thu APK này. |
| Cross-platform | Core Rust qua UniFFI, deviceId/sequence/bootId/revision cục bộ | Chưa có iOS/Wear app, workout sync/outbox/inbox, protocol xung đột hoặc StoreKit. `syncAccount` hiện chỉ đồng bộ quyền/trial, không đồng bộ nhật ký. |
| Tài khoản trên máy | Namespace Android riêng, guest adoption, process restart có kiểm soát | Core vẫn dùng `local-owner` trong từng DB; chưa có canonical account ID xuyên thiết bị, cloud backup hoặc gộp hai account đã tồn tại. |

Baseline chỉ là tình trạng ban đầu của kế hoạch, không đánh dấu các task dưới đây là DONE.

## 4. Thứ tự thực thi và các cổng nghiệm thu

1. **Ưu tiên G1:** rà T01/T13–T15 và sửa lỗi phone hiện có; đồng thời hoàn thiện source/kiểm tra cục bộ T10–T12/T18/T19. T05 phải kiểm tra các quy tắc Android đang dùng; phần chuẩn hóa đa nền tảng tiếp tục ở G2. T02–T04 có thể thiết kế song song để tránh migration phá dữ liệu G1, nhưng không chặn G1 chỉ vì chưa có client khác.
2. **Khi user yêu cầu build tích lũy:** compile/test Android, nâng cấp dữ liệu và thử máy thật; khi chuẩn bị G1, tạo release AAB với package/signing production riêng sau khi được giao quyền. Không dùng APK debug làm bằng chứng store.
3. **Khi user cấp cấu hình/quyền:** nghiệm thu T10–T12 với provider và Play sandbox; hoàn thành store listing, privacy, beta và vận hành theo G1. Đưa G1 lên Play chỉ sau cổng G1 và duyệt phát hành.
4. **Sau G1, chuẩn bị G2:** T02–T05 chốt contract/identity và quy tắc dùng chung. D01 quyết định đồng hồ chỉ điều khiển phone hay tự ghi độc lập. Trường hợp tự ghi cần T06–T07/T09 trước release; T08 theo D02. T16 nghiệm thu trên wearable được chọn, rồi phát hành G2.
5. **Sau G2, chuẩn bị G3:** hoàn tất T06–T07/T09 nếu G2 chỉ điều khiển phone; T17 làm iPhone/StoreKit, T22 làm Apple Watch; nghiệm thu Android–iOS–watch và store/privacy/operation mới, rồi phát hành G3.
6. **Mỗi lần phát hành:** T18–T20 phải có bằng chứng riêng cho phiên bản và nền tảng tương ứng. Không gọi sync-ready chỉ từ mô phỏng, hoặc gọi toàn bộ lộ trình DONE khi G2/G3 còn mở.

### Điều kiện để nói “đã sync đa thiết bị”

Cùng tài khoản, hai client độc lập có thể ghi offline, truyền lại khi có kết nối, nhận cùng kết quả sau retry/out-of-order và sau xóa; không trùng phiên, không lẫn chủ dữ liệu, không cộng hai tuyến GPS vào nhau. Có build/client và trace kiểm thử thực, không chỉ sơ đồ hoặc Rust models. Chỉ backend emulator + hai client mô phỏng thì gọi là protocol/engine verified, chưa gọi iOS/Wear verified.

## 5. Backlog chi tiết

### T01 — Kiểm chứng baseline Android mới

**Ưu tiên P0 · IN_PROGRESS · APK debug 30/12 build pass; lỗi locale đã được user xác nhận hết nháy trên Pixel 9a, còn các ca nghiệm thu khác.**

- Cách làm: rà manifest/Context namespace, WorkManager manual init, AccountRestartActivity/NoDisplay, Firebase/Credential Manager/Billing API; khi được yêu cầu thì regenerate UniFFI/native libs, compile, chạy Kotlin/Robolectric/Compose tests hiện có và 5 routing tests. Giữ app ID/key debug hiện tại khi cài đè nếu không có chỉ dẫn khác.
- Xong khi: build/test phù hợp pass; mở diary legacy không mất dữ liệu; đổi locale không mất scope; Sign out/switch không mở nhầm DB/media; process restart không lặp hoặc làm sống lại worker của user cũ.
- Bằng chứng: source SHA, lệnh/kết quả, ABI/SDK, báo cáo test và ca nâng cấp từ APK cũ. APK chỉ tạo theo yêu cầu, trả đúng `android/app/build/outputs/apk/debug/app-debug.apk`.
- Chưa đủ: parse Kotlin hoặc unit Rust pass không thay compile/SDK test.

- Build theo yêu cầu 30/12/2026: `:app:assembleDebug` pass; Rust/UniFFI + Android compile/ARM64/x86_64 package đã thực hiện, apksigner/zipalign pass. Sửa import Properties trong Gradle, pin Firebase BoM 34.18.0 tương thích Kotlin 2.2. Artifact/hash/lệnh/giới hạn ở [docs/BUILD_REPORT.md](docs/BUILD_REPORT.md). T01 giữ CODE_READY vì chưa unit/Compose/routing test, cài đè/migration và SDK/device acceptance. Các ghi chú “chưa compile” trước build trong T13–T15 là lịch sử, không phải tình trạng artifact mới.
- Lượt T01–T05 tối 30/12: 88 Android/JVM tests và lint 0 error; sửa guard quyền GPS ở điểm đăng ký Fused Location và đặt style API27 vào `values-v27`. APK mới cài **mới** và mở được trên Pixel 9a, chưa có bài nâng cấp từ database/phiên bản cũ hoặc nghiệm thu account/GPS/media đầy đủ. Xem đầu [BUILD_REPORT](docs/BUILD_REPORT.md). T01 vẫn CODE_READY.
- Review device sau cài: đổi VI→EN lần đầu chớp và về Home. Event log Android ghi `wm_relaunch_resume_activity` và destroy/create MainActivity gần thời điểm đổi locale; chưa đủ chứng cứ quy nguyên nhân sâu hơn. Source mới lưu đích Profile một lần qua relaunch/remount, ghi debug trace cho locale/lifecycle/tab và thêm mục chia sẻ log trong bản debug. APK sửa lỗi đã build/cài mới ngày 30/12; chờ user test để xác nhận còn chớp hoặc reset tab hay không. T01 vẫn IN_PROGRESS.
- User test APK hash `ce619b65…e8008b8`: VI→EN không còn nháy. Debug trace 22:51 ghi `activity_configuration` sau VI→EN và EN→VI, không có `main_destroyed`/`main_created` giữa các lần đổi; event log không có `wm_relaunch_resume_activity` mới. Đây là nghiệm thu riêng lỗi locale trên Pixel 9a, chưa thay ca nâng cấp diary legacy/account isolation của T01.

### T02 — Chốt ranh giới core và hợp đồng đa nền tảng

**P0 · IN_PROGRESS · draft contract và vector đầu tiên đã có.**

- Cách làm: kiểm kê từng model/API/storage field hiện có; ghi contract Android/iOS/wearable và backend. Tách business model dùng chung khỏi UI/Context/SDK; quy định đơn vị, null/unknown, lỗi, giới hạn payload và chủ sở hữu dữ liệu. Chốt phiên bản protocol/schema và cách nâng cấp.
- Xong khi: có bảng mapping field/API và quyết định rõ cho từng nơi đang đặc thù Android; có danh sách migration cần thiết; hợp đồng không phụ thuộc đường dẫn, Firebase SDK object hoặc đồng hồ của riêng một thiết bị. Chốt phạm vi sync text/GPS/metadata trước, media ở T08.
- Bằng chứng: tài liệu contract trong repo + test vectors; mọi quyết định còn mở được ghi ở mục 7, không tự gọi là đã được user duyệt.
- Đã thêm [CORE_CONTRACT](docs/CORE_CONTRACT.md) kiểm kê các domain chính và ranh giới adapter; còn mapping field đầy đủ/typed payload và D03 nên chưa DONE.

### T03 — Canonical identity và migration dữ liệu cũ

**P0 · IN_PROGRESS · kiểm kê/draft; apply lên app thật phụ thuộc T01 và D03.**

- Cách làm: định nghĩa account ID ổn định của Kinetra, mapping identity provider và store customer; device ID/installation ID/source ID có vòng đời rõ. Map namespace Android và `local-owner` cũ sang canonical owner, giữ session/media IDs. Không đổi dữ liệu chỉ vì user đổi phương thức login.
- Xong khi: migration idempotent, không mất hoặc nhân đôi buổi/ảnh; ngắt migration rồi chạy lại được; A không đọc/ghi được B qua FFI, file, URI, cache, widget hoặc worker. Guest adoption là lựa chọn rõ, không âm thầm gộp account.
- Test: legacy có/không dữ liệu, nhiều account trên một máy, reinstall, liên kết provider, lỗi I/O giữa chừng và rollback/khôi phục được định nghĩa. Nếu gộp hai account đã tồn tại chưa có cơ chế xác minh cả hai thì phải từ chối rõ, không tự merge.
- Đã xác định namespace Android dùng Firebase UID hash nhưng SQLite/media scoped vẫn là `local-owner`; draft migration ở CORE_CONTRACT. Không rewrite dữ liệu trên máy user khi canonical ID và transactional migration chưa chốt/kiểm thử.

### T04 — Wire models và versioning trong Rust

**P0 · IN_PROGRESS · envelope v1 đã có; protocol hoàn chỉnh phụ thuộc T02/T03.**

- Cách làm: model versioned envelope cho operation/record: account, entity, operation ID, actor device, base/entity revision, source sequence và thời gian UTC; monotonic time/boot chỉ có nghĩa trong nguồn tương ứng. Quy định create/update/delete, ordering, idempotency và lỗi unsupported version.
- Xong khi: serialization test vectors dùng được cho Kotlin/Swift/backend; duplicate/unknown/missing field và phiên bản cũ/mới có hành vi xác định. Không nhận thành công rồi âm thầm bỏ trường/dữ liệu tương lai. Mét, m/s, ms, WGS84, timezone và giá trị chưa xác định nhất quán.
- Test: round-trip, dữ liệu hỏng/quá lớn, đổi timezone/DST, restart/boot khác, compatibility tối thiểu phiên bản hiện tại + phiên bản trước nếu được hỗ trợ.
- Đã thêm Rust `wire.rs`, fixture v1 và 4 tests round-trip/invalid/future version/size. Đây mới là envelope; payload chưa typed, không có decoder Kotlin/Swift/backend hay protocol sync thật. v0 wire chưa từng tồn tại để hỗ trợ ngược.

### T05 — Đồng nhất nghiệp vụ Rust và FFI

**P1 · IN_PROGRESS · phần analytics đã có; phần tiếp theo phụ thuộc T02.**

- Cách làm: rà History/editor/Recap chọn khoảng ngày, offline visit/offer ledger và quyền còn trùng ở Kotlin. Chuyển phần nghiệp vụ có ích sang Rust, giữ renderer/formatting/geocoder/SDK ở adapter. Không gọi FFI cho từng pixel/UI frame hoặc đưa byte ảnh/video qua FFI.
- Xong khi: mỗi quy tắc có một nguồn quyết định, Kotlin/Swift chỉ chuyển input và hiển thị output; test hồi quy chứng minh cùng kết quả/định nghĩa trước đó. Mọi đổi định nghĩa phải ghi riêng và có đồng ý sản phẩm.
- Bằng chứng: API mới, mapping caller, fixtures và tests; benchmark khi tuyên bố tăng tốc. Core Rust host pass chưa chứng minh hiệu năng UI.
- Đã chuyển điều kiện offer bản đồ offline (có lượt saved trước đó trong vùng + chưa ghi quyết định) sang Rust/UniFFI, giữ Geocoder/ledger/WorkManager ở Android; 1 test policy Rust và Kotlin compile/JVM suite pass. Còn rà History/editor/Recap và quyền trùng để DONE.

### T06 — Outbox/inbox bền vững và engine đồng bộ offline

**P0 · TODO · phụ thuộc T03/T04.**

- Cách làm: ghi mutation + outbox cùng transaction SQLite; inbox/dedupe/ack/cursor bền vững; truyền theo batch/chunk với retry/backoff/cancel. Không xếp network await vào luồng xử lý mẫu GPS. Định nghĩa thời điểm item được ack và được dọn.
- Xong khi: crash ở trước/sau send/ack không mất mutation hoặc tạo bản sao; retry cùng operation không tăng tổng; mất mạng không Pause; batch lớn không khóa GPS hoặc tải toàn DB/route vào UI. Test transport giả lập trước khi nối dịch vụ.
- Test: duplicate/out-of-order, ack mất, timeout, reboot, hết dung lượng, hàng đợi dài và account switch. Giữ counters/hash/log không lộ tọa độ/token.

### T07 — Backend sync nhật ký và phân quyền

**P0 · TODO · phụ thuộc T03/T04/T06; deploy cần cấu hình/quyền user.**

- Cách làm: API upload/pull incremental theo canonical owner, xác thực server-side, transaction/version precondition và cursor; dữ liệu workout tách khỏi purchase/Family. Viết emulator tests và quota/batch limits trước khi deploy.
- Xong khi: hai client mô phỏng hội tụ sau ghi offline/retry, A không đọc/ghi B dù giả account ID; Family không mở nhật ký thành viên. Truy vấn lịch sử phân trang, không nhân đôi session/route chunk khi retry.
- Bằng chứng: emulator/integration suite, API contract, trace 2 client và kế hoạch monitoring/cost. Firebase project tồn tại không đồng nghĩa đã có sync.

### T08 — Đồng bộ media có lựa chọn và giới hạn

**P1 · TODO · phụ thuộc T04/T07; quota/phạm vi lưu cloud cần chốt.**

- Cách làm: định nghĩa metadata và blob IDs, upload/download resume/chunk/checksum, thumbnail và original riêng; file tạm → file hoàn chỉnh atomically; consent/Wi-Fi/budget/cancel và xóa. Cho metadata/tuyến sync trước nếu chưa chọn sync ảnh/video.
- Xong khi: D02 chốt phạm vi. Nếu chọn media cloud, retry không tạo thêm ảnh, không hiện file dở; thiếu dung lượng hoặc từ chối upload vẫn giữ original và tracking; account switch/xóa không lộ URI hoặc tiếp tục upload nhầm owner. Nếu chọn chỉ media local, mọi client/store listing nói rõ giới hạn, không có upload ngầm và các đường dẫn sync media không còn chạy; bằng chứng kiểm tra được lưu trước khi tick DONE.
- Test: ngắt ở nhiều mốc, ảnh/video dọc/ngang, lớn/nhỏ, hash sai, quota, token hết hạn. Không mặc định upload mọi ảnh hoặc hứa video cloud không giới hạn.

### T09 — Xung đột, xóa và hội tụ giữa thiết bị

**P0 · TODO · phụ thuộc T04/T06/T07; media sau đó áp dụng cùng quy tắc.**

- Cách làm: quy tắc riêng cho ghi chú/cover/settings, dữ liệu buổi đã lưu và tuyến append-only; tombstone + generation/watermark, quy tắc full resync cho client quá cũ. Không chỉ dùng wall-clock last-write-wins cho mọi dữ liệu.
- Xong khi: xóa trên A, B offline lâu rồi reconnect không làm dữ liệu sống lại; note/cover đồng thời có kết quả xác định và không mất tham chiếu media; account xóa/recreate không nhận outbox của account cũ. Retention tombstone được chốt cùng T18.
- Test: mutation cùng entity, lệch giờ, user xóa trong lúc upload, hai thiết bị sửa offline, cursor cũ, tombstone đã purge. Cần chứng minh hội tụ bằng property/replay tests.

### T10 — Cấu hình identity/store/backend thật

**P0 cho commerce release · BLOCKED bởi user chủ tài khoản; không chặn T02–T09 cục bộ.**

- Cách làm: theo `docs/COMMERCE_SETUP.md`: chốt production package/signing, Firebase/provider/App Check, Meta/key hashes/redirect, Play merchant/SKU/base plans/testers, Android Publisher/RTDN, budget và monitoring. Secret ở kênh cấu hình phù hợp, không Git/APK.
- Xong khi: từng provider login/link/reauth thật; callable xác thực/App Check thật; internal-test app truy vấn đúng 5 gói/giá và giao dịch sandbox; RTDN test hoạt động. Có bằng chứng runtime và phân quyền tối thiểu.
- Chỉ tạo/bật billing/deploy sau quyền user. Không cần mật khẩu/OTP của user trong chat. Chưa tạo dự án được thì giữ BLOCKED, ghi đúng cấu hình còn thiếu.

### T11 — Nghiệm thu trial, billing và quyền dùng chung

**P0 cho commerce release · CODE_READY · phụ thuộc T01/T10, identity contract T03.**

- Cách làm: test SDK thật cho trial 72h, restore, pending, ack retry, hủy/gia hạn/grace/on-hold/refund/revoke, replacement/deferred và Lifetime dừng renewal cũ. Model entitlement chung có source/store/expiry/verification; mỗi store có adapter xác minh riêng.
- Xong khi: đủ 5 SKU theo plan; không cấp quyền từ callback chưa verify; không mua trùng do retry; trial không reset qua reinstall/provider link; offline lease hết đúng hạn và GPS vẫn ghi. Android/iOS dùng cùng quyền account khi adapter iOS được triển khai, không giả Google receipt thành App Store receipt.
- Bằng chứng: sandbox purchase IDs đã che dữ liệu nhạy cảm, state transitions và test expired/offline. Chính sách store/địa bàn kiểm tra ở thời điểm phát hành, không lấy mức phí/quy tắc cũ làm cố định.
- Cổng G1 kiểm chứng đầy đủ trên Android/Play, gồm quyền account qua đăng nhập lại; phần StoreKit/quyền xuyên Android–iOS nghiệm thu lại ở G3. T11 chỉ DONE khi toàn bộ tiêu chí đa store của task đạt; G1 có thể qua khi phần Android/Play đạt và giới hạn được công bố rõ.

### T12 — Account, migration, Family và xóa end-to-end

**P0 · CODE_READY · phụ thuộc T01/T03/T10; phân tán phụ thuộc T09.**

- Cách làm: chạy 5 routing tests, SDK linking/collision/reauth, legacy/guest adoption/separate account, switch khi background/rotate, export/notification/widget cleanup. Nghiệm thu Family 4 người, lời mời hết hạn/dùng lại/ghế cuối/rời/giải thể; xóa có recent auth, cancel renewal, fences/retry và cleanup.
- Xong khi: không lộ dữ liệu giữa account; owner không xem dữ liệu member; account xóa không còn truy cập hoặc tự được tạo lại bởi request cũ. **Phải giải quyết ca response xóa bị mất hoặc auth bị xóa trước khi client nhận xác nhận**, không chỉ case server trả success; dọn local đáng tin cậy mà không xóa namespace người khác.
- Test: process kill tại từng bước, lỗi I/O/network, dữ liệu cũ, pending payment, owner xóa group, thiết bị thành viên offline. Chốt/duyệt chính sách khôi phục Lifetime sau xóa; source hiện tại mất liên kết mua và chưa phải quyết định sản phẩm đã duyệt.
- Cổng G1 yêu cầu account/Family/xóa và cách ly trên Android + backend thật, kể cả response xóa bị mất. Hội tụ nhật ký trên nhiều thiết bị theo T09 là cổng G2 nếu đồng hồ ghi độc lập, muộn nhất G3 khi có iPhone; không được quảng bá trong G1.

### T13 — Hồi quy UI và toàn bộ luồng Android

**P0 · IN_PROGRESS · lỗi locale trên Pixel 9a đã có sửa source, chờ build/thiết bị.**

- Cách làm: checklist so HTML ở 360/412 dp, sáng/tối, VI/EN, font lớn, TalkBack và vùng chạm. Kiểm tra photo sheet không cắt đáy, avatar preview/edit, đổi locale, Start/ripple, GPS preview/location prompt, ⓘ/theme/marker môn.
- Xong khi: Camera/Calendar/album/Story ảnh-video/Share/Recap/widget và notification actions hoạt động đúng quyền; preview = file xuất; cancellation không ghi kết quả cũ vào view mới; gallery không bị dùng làm ảnh camera buổi tập ngoài quy tắc plan.
- Bằng chứng: test tự động phù hợp + ảnh/video device ghi build/SHA; codec/orientation/sharesheet/camera thật chưa test thì không đánh DONE. Không dùng bản mẫu mock làm bằng chứng production.

- Review Calendar 30/12/2026 (yêu cầu mới): thêm Tuần/Tháng ghi nhớ lựa chọn, mặc định Tuần; tuần 7 ngày T2–CN, ảnh 2 cột tỉ lệ vuông, thumbnail đọc tối đa 640 px thay vì khoảng 160 px. Tháng giữ lưới 7 cột. Ngày đang chọn, lọc môn, Hôm nay, chuyển kỳ/năm và album giữ được; recap khởi tạo theo chế độ. Adapter tuần nạp metadata 1–2 tháng từ core, chọn 7 ngày, tổng tính qua `summarizeDashboard` Rust; không trùng tổng Kotlin và không đổi schema. Chưa có API week snapshot atomic riêng; hai tháng giao ranh được đọc tuần tự, cần kiểm tra refresh khi có ghi đồng thời.
- Bằng chứng: 6 JVM geometry tests (tuần/tháng, giao tháng/năm, leap day, tuần kề nhau) và 11 Rust analytics tests pass; PSI 77/0, XML/EN–VI/reference checks và diff. Chưa compile/Compose/device. Còn nghiệm thu 360/412 dp, font lớn/TalkBack, theme/locale, chuyển Tuần/Tháng/lọc nhanh, tuần giao tháng, ảnh/video/bìa thiếu và mở lại preference. Xem ghi chú mới trong [docs/M3_CAMERA_CALENDAR.md](docs/M3_CAMERA_CALENDAR.md).

- Review Audio 30/12/2026 (user thay yêu cầu UI trước): dòng Thông báo giọng nói dùng `SettingsRow` chung có chevron, bấm cả hàng mở dialog. Bỏ gear và Switch trên hàng; đưa Switch ON/OFF vào dialog cùng Thử giọng và Xong. Record/Cá nhân dùng chung preference/callback hiện có, không đổi nội dung mẫu hoặc gate Trial/Premium. Cập nhật UI test cũ theo hành vi điều hướng; chưa chạy Compose test/compile/thiết bị. Chỉ kiểm tra cú pháp, call sites và resource tĩnh; không build APK.

- Review Cá nhân 30/12/2026: bỏ mục “Widget màn hình chính” và nhánh pin-widget chỉ được gọi từ mục này. Phạm vi là menu Cá nhân; provider/widget đã tồn tại trên launcher không bị xóa trong lượt sửa UI này. Kiểm tra cú pháp/call sites/diff, chưa compile/device, không build APK.

- Review screen capture 30/12/2026: bỏ hai `FLAG_SECURE` còn sót ở ShareStudioActivity (Story/Recap/media picker) và ExportActivity. Main/Camera không bật secure flag, viewer dùng SecureOff; map dùng texture mode, CameraX preview COMPATIBLE. Video review và album viewer chuyển sang XML PlayerView texture_view, fit + controls giữ như trước; Story đã dùng texture_view. Không tự thêm overlay khi chụp/quay. Cần thử video/codec/Compose clipping/FPS-pin và screenshot/screen recorder thật ở các màn/popups sau build. Kiểm tra PSI/XML/resource/call sites/diff; chưa compile/device, không build APK.

- Review Chỉnh sửa hồ sơ 30/12/2026: bỏ supporting note tối đa 40 ký tự và nhãn nhìn thấy “Tên hiển thị”, giữ ô nhập tên/validation/lưu. Nút chữ Đổi ảnh đại diện thay bằng badge pencil ở góc dưới phải avatar với vùng chạm 48 dp, mở cùng image picker; label vẫn có cho TalkBack. Giữ chọn lại/giữ ảnh cũ, Save/Cancel. Kiểm tra PSI/XML/resource/diff, chưa compile/device, không build APK.

- Review Audio sau APK `fa035a28…` (30/12/2026): trạng thái hiển thị bằng loa bật/loa gạch chéo trong row và tiêu đề dialog; bỏ subtitle Đang bật/tắt, dòng Thông báo mỗi kilomet và Switch. Nút Xong thay bằng Bật/Tắt theo hành động ngược trạng thái hiện tại, toggle/persist ngay và giữ popup mở; Thử giọng thay icon micro có nhãn truy cập, vẫn phát TTS mẫu, không thu âm. Hướng dẫn VI/EN dùng “mỗi kilomet”, phần đạp xe thành đoạn mới. SettingsRow thêm modifier tuỳ chọn để giữ stateDescription cho TalkBack, không hiện text trạng thái. UI test row đã cập nhật, chưa chạy; kiểm tra PSI/XML/reference/call sites/diff. Chưa compile/build lượt sửa này, APK đã bàn giao trước không chứa thay đổi.

- Review Ngôn ngữ/Giao diện sau APK 30/12/2026: bỏ Thiết lập, appearance selector 3 mục và language row/hint; header Profile thêm badge VI/EN mở picker 2 radio options, chọn sẵn `AppLanguage.locale(context).language` thay mode `system`. Internal defaults hệ thống và override người dùng được giữ, không reset preference hoặc đổi lifecycle locale. Theme icon toggle chỉ sáng/tối theo trạng thái hiện tại; private notification chuyển vào danh sách chính. Call sites Profile/main/debug preview được cập nhật; PSI 77/0, resource/call-site/diff checks; chưa compile/UI/device, không build APK. Cần thử fresh settings + máy VI/EN, override cũ/system locale/theme thay đổi, chọn/persist/reopen, đổi ngôn ngữ lúc đang ghi và nháy màn hình.
- Pixel 9a sau APK `fadffcdf…32b703`: user thấy lần đầu VI→EN chớp và về Home. Source mới giữ tab Profile qua locale relaunch/remount, log các mốc vào file debug private có giới hạn và cho chia sẻ từ Cá nhân. Chưa build lại; cần thử VI→EN lần đầu, EN→VI, đang ghi, đổi theme/rotation và xác nhận không reset tab/phiên. Xem [LANGUAGE_FLICKER_FIX](docs/LANGUAGE_FLICKER_FIX.md).

- Review chuông thông báo sau APK 30/12/2026: thêm chuông sau VI/EN và theme ở ngoài cùng phải header Cá nhân. Home/Profile dùng cùng callback mở popup rỗng VI/EN cho cập nhật/giải chạy; bỏ hành vi chuông Home dẫn sang Android Settings. Không badge/sự kiện giả, không thêm SDK push/quyền/traffic/backend. User xác định nội dung cập nhật và giải chạy sẽ dùng sau; feed/push/read-unread chưa triển khai và không được đánh DONE. Kiểm tra PSI/XML/reference/call sites/diff; chưa compile/UI/device, không build APK.

- Review notifications sau APK 30/12/2026: HTML tự chứa [Kinetra_Notifications_Preview.html](Kinetra_Notifications_Preview.html) có thu gọn/mở rộng/lock screen, Sáng/Tối, 3 môn, Pause/Resume/GPS yếu/mô phỏng. Đã render/xem desktop tối và mobile sáng/đạp xe/GPS yếu bằng Firefox. Bỏ option/state/private preference branch trong Android, luôn PUBLIC/full metrics và channel mới PUBLIC. Chưa thay native BigText sang thiết kế mới; chưa xác định nguyên nhân lock-screen bị ẩn trên máy user (thiếu quyền/channel/OEM logs), không tự bypass cài đặt channel. Chi tiết [docs/WORKOUT_NOTIFICATIONS_REVIEW.md](docs/WORKOUT_NOTIFICATIONS_REVIEW.md). PSI 77/0, XML/call sites/JS/HTML/diff checks; chưa compile/device, không build APK.

- Review HTML notification tiếp theo 30/12/2026: bỏ header “Buổi tập đang diễn ra” và cảnh báo GPS lặp phía dưới; chỉ giữ “Đang tập · GPS yếu” góc trên. Nhãn ba trạng thái Đang tập/Tạm dừng/Đã hoàn thành, thêm preview hoàn thành. App mark dùng nguyên hình học logo trong Kinetra_Brand.html thay icon nhịp sóng sai; original assets không đổi. JS/HTML/brand-path checks và render Firefox desktop/GPS yếu đạt; chỉ sửa HTML/tài liệu, không native/build.

- Triển khai native notifications 30/12/2026 theo user chốt HTML: adapter `WorkoutNotifications` + RemoteViews 48/215 dp, header logo Kinetra chuẩn, 3 trạng thái và GPS chỉ ở status; full metrics, Chronometer activeMs, unknown legacy giữ “—”, BigText fallback. “Pace TB” phản ánh đúng metric Rust. Pause/Resume có token theo phase/session/instance để chặn lệnh cũ/nhấn lặp; Finish mở xác nhận khi paused. SAVED đã commit mới post thông báo hoàn thành, discard không post; tap mở đúng active/saved session, bỏ extra sau xử lý. Cảnh báo notification permission/channel/lockscreen restriction với link Settings, không auto pause hoặc override kênh user tắt. `8` host policy tests + `23` Rust session tests pass; PSI `81/0`, XML/refs/RemoteViews ID/height/API checks. `3` SDK tests viết nhưng chưa compile/chạy, chưa native/device/lockscreen, không APK. Chi tiết [docs/WORKOUT_NOTIFICATIONS_REVIEW.md](docs/WORKOUT_NOTIFICATIONS_REVIEW.md).

### T14 — GPS/khôi phục và điều khiển buổi tập

**P0 · IN_PROGRESS · Rust tests pass; cần trace/thiết bị và T01.**

- Cách làm: replay cùng fixture và trace thực ba môn, đứng yên, cua, hầm, GPS yếu/mất rồi về, không mạng, pause/resume thủ công, tắt màn hình, kill process/reboot và stale notification command. Giữ monotonic time theo device/boot, không cộng thời gian/quãng đường không quan sát được khi recovery.
- Xong khi: không tự Pause, không ghost route đứng yên, không nhân phiên/split/lệnh; lưu/mở lại được buổi dài khi offline/tắt màn hình. Sai số ngoài trời thoáng mục tiêu <2% trên tuyến có tham chiếu được ghi lại; vượt thì điều tra, không tự nới ngưỡng.
- Bằng chứng: trace được user đồng ý dùng và đã xử lý riêng tư, model máy/OS/build/môi trường; chỉ synthetic fixtures thì chưa DONE.

- Cập nhật 30/12/2026 theo yêu cầu “mượt như Google Maps”: adapter Android chung `WorkoutLocationSource` ưu tiên Fused Location (Play services Location 21.4.0), GPS dự phòng khi không hỗ trợ/lỗi/im lặng; watchdog và retry sau khi bật lại vị trí/quyền, generation guard loại callback cũ. Preview nhường nguồn cho foreground service trước Start; mất GPS/mạng không đổi phase.
- Hiển thị: vị trí raw riêng với route/metrics Rust, giữ vị trí cuối khi stale, vòng sai số và màu stale; tween marker/camera 700 ms, giữ anchor cho jitter nhỏ, không tự fit toàn tuyến mỗi fix; pan tay ngưng follow đến khi recenter. Không dùng tween để ingest/lưu route/tính km, không ép tuyến vào đường phố hoặc tự đoán chuyển động khi mất tín hiệu. Giữ nguyên accuracy gate metrics Rust ≤10 m.
- Bằng chứng lượt này: 12 JVM policy tests (3 setup, 4 delivery, 5 display) chạy trực tiếp với Kotlin compiler/JUnit, không Gradle/app; 23 Rust session tests pass; Kotlin PSI 75 files/0 parse errors và đối chiếu API MapLibre 13.8.1 cached. Chưa resolve/compile dependency Android mới, chưa chạy SDK/device hoặc đo FPS/pin/sai số. Chi tiết: [docs/GPS_LOCATION_REVIEW.md](docs/GPS_LOCATION_REVIEW.md).
- Tiếp theo: khi user yêu cầu build, compile và kiểm thử task/callback race, không GMS, precise/approximate/revoke/restore, GPS/network off/on, màn hình tắt và handoff; so trace cùng máy/tuyến với app tham chiếu. Chỉ nghiệm thu độ mượt/độ chính xác sau bằng chứng thiết bị, không cam kết tương đương Google Maps từ source/host tests.

### T15 — Offline map và dữ liệu vùng

**P0 cho offline V1 · CODE_READY cho vùng nhỏ; gói tỉnh/thành TODO.**

- Cách làm: test consent/lần hai theo vùng, không tải khi từ chối, resume sau mạng/dung lượng/reboot, light/dark đủ asset khi airplane mode, quota cả hai style và account switch. Tách GPS khỏi tiến độ map. Rà native FileSource/cache theo namespace thực.
- Xong khi: vùng nhỏ đã tải render hoàn toàn offline, không tải trùng/âm thầm tiếp tục khi chưa đồng ý, không vượt giới hạn đã chốt/nguồn cho phép. Mất mạng chỉ có thể làm nền map thiếu, tuyến GPS vẫn lưu.
- Nếu triển khai gói tỉnh/thành: pipeline riêng, manifest region/version/bounds/size/hash, staging → verify → replace, nguồn/phân phối hợp lệ, CDN/quota được chủ app chấp thuận. Không gọi bounded region hiện tại là đã tải trọn tỉnh.

### T16 — Wearable vertical slice và quyền sở hữu phiên

**P1 · TODO · phụ thuộc T02–T05; nếu đồng hồ ghi độc lập thì thêm T06–T07/T09. Lựa chọn thiết bị thực ở D01.**

- Cách làm: dựng adapter mô phỏng trước rồi wearable/hardware đã chọn. Cùng contract cho Start/Pause/Resume/Finish và snapshot. Nếu chỉ điều khiển phone, GPS/SQLite ở phone và lệnh watch không tạo phiên độc lập. Nếu tự ghi, dùng core/contract cho lưu/truyền buổi offline và nghiệm thu sync. Chọn nguồn ghi chính rõ; phương án ban đầu là một owner cho một recording, không tự handoff giữa buổi. Handoff nếu cần phải có protocol và test riêng.
- Xong khi: start từ một phía không tạo hai buổi; remote command có operation/session/device/expected-state, retry không lặp tác dụng; lệnh cũ không tác động phiên mới. Nguồn GPS hai thiết bị không bị trộn thành tuyến giả.
- **Disconnect/lease timeout không tự Pause tracking.** Chỉ chặn/làm rõ quyền ghi hoặc lệnh remote không an toàn, giữ dữ liệu local để sync sau. Đồng hồ độc lập giữ được buổi rồi đồng bộ lại nếu đó là phạm vi thiết bị đã chọn.
- Bằng chứng: ít nhất một phone–watch client thật, trace disconnect/reconnect/offline, clock/boot khác. Fake watch chỉ nghiệm thu contract, không nghiệm thu Wear OS/Apple Watch.

### T17 — iOS/Swift adapter và tương thích Rust

**P1 · TODO · phụ thuộc T02–T07/T09; build/device cần macOS/Xcode/SDK phù hợp.**

- Cách làm: Swift UniFFI bindings và đóng gói Rust cho simulator/device, adapter lifecycle/location/storage, UI SwiftUI; chạy cùng fixtures/contract conformance như Android. StoreKit/identity/Live Activities theo từng mốc riêng, không nhét Android SDK vào core.
- Xong khi: Android và iOS cho cùng kết quả core trong sai số quy định; một phiên offline trên mỗi client sync được và không nhân đôi; migration/schema/version tương thích. StoreKit phải xác minh server-side trước khi bán trên iOS.
- Bằng chứng: build/test trên Xcode, simulator và thiết bị cho background/location; kiểm tra yêu cầu login/store/quyền hiện hành khi tới mốc. Nếu môi trường chưa có Mac, chuẩn bị source/fixtures nhưng ghi BLOCKED cho chứng cứ iOS, không giả lập thành pass.

### T18 — Privacy, Lifetime, dữ liệu và giấy phép

**P0 trước release · CODE_READY ở mức bản nháp/inventory; cần user chốt thông tin/chính sách.**

- Cách làm: hoàn thiện privacy VI/EN, terms, operator/contact/market/age; URL public hỗ trợ/xóa ngoài app; Data Safety/App Privacy theo SDK thực. Duyệt retention 90 ngày hiện tại, quyền đồng bộ media, Lifetime và account deletion. Đối chiếu tombstone retention với T09.
- Xong khi: hết placeholder, hành vi code khớp tài liệu, URL hoạt động và đọc được trong app/store, có duyệt nội dung chủ app. Resolve dependency graph Android/native, thu notice/source/license/asset đầy đủ; giữ gate MPL/LGPL/ODbL cần review, không tự đổi allowlist để cho pass.
- Bằng chứng: policy version/URL, checklist dữ liệu, SBOM đã resolve đúng artifact, notices/asset quyền và kết quả review. `DEPENDENCY_INVENTORY.json` hiện chỉ là inventory từ source/lockfiles, chưa phải clearance release.

### T19 — Benchmark và vận hành

**P0 trước release · TODO · phụ thuộc build được cho phép; server thật sau T10.**

- Cách làm: đo cùng dataset/device/build trước-sau; p50/p95, CPU/PSS, frame/cold start và pin. Theo mục tiêu plan: cold/warm <800/300 ms, GPS sample <5 ms, Home/Calendar/history <200/150/100 ms, camera <500 ms, màn hình tắt <100 MB PSS và pin <5%/giờ; màn hình bật <12%/giờ theo điều kiện kiểm soát. Đánh giá kích thước gói phát hành theo ABI với mục tiêu <50 MB.
- Xong khi: có báo cáo có thể lặp lại, môi trường/độ sáng/mạng/thời lượng rõ, nguyên nhân và phương án cho mục tiêu chưa đạt. Không dùng benchmark Linux host để tuyên bố pin/tốc độ Android.
- Backend: metrics/log sanitized, alert/budget/quotas, retry/deletion jobs/RTDN, paging và backup/restore/runbook; chứng minh không log token/toạ độ/path riêng. Test local không tự nghiệm thu vận hành production.

### T20 — Release và nghiệm thu cuối

**P0 cho từng lần phát hành · BLOCKED vì G1 chưa đủ bằng chứng.**

- Cách làm: tổng hợp phiên bản schema/FFI/protocol/min-supported-client, app version/signing, checklist permissions/store/brand/license/privacy, internal/closed beta và xử lý lỗi. Bám quy tắc store tại thời điểm gửi.
- Xong từng cổng khi: toàn bộ ô G1, G2 hoặc G3 ở mục 0.3 đạt trên phiên bản tương ứng, không còn lỗi P0/P1; có release candidate, bằng chứng store/beta và chủ app duyệt bản phát hành. T20 giữ các biên bản riêng; task chưa đến giai đoạn vẫn mở. Toàn bộ lộ trình chỉ DONE sau G3.
- Artifact/build/publish: chỉ theo yêu cầu user. Ghi hash, app ID, version, signing fingerprint, commit, môi trường và báo cáo. Không tự upload hoặc thu phí thật.

### T21 — README giới thiệu sản phẩm và tài liệu phát triển

**P1 · DONE · yêu cầu bổ sung của user ngày 29/12/2026; chỉ thay tài liệu.**

- Cách làm: viết README tập trung giới thiệu Kinetra, trải nghiệm/tính năng và ảnh minh họa có ghi rõ dữ liệu mẫu; chuyển hướng dẫn kỹ thuật sang `docs/DEVELOPMENT.md`, lưu nội dung README cũ ở `docs/archive/README_DEVELOPMENT_2026-12-29.md` và sửa đường dẫn tương đối.
- Xong khi: trang chính không còn log build/test hoặc ghi chú review; phân biệt Android đang phát triển với roadmap iOS/wearable/sync; tài liệu kỹ thuật và nội dung cũ vẫn tìm được, các liên kết/ảnh nội bộ tồn tại. Không thay source, tài nguyên gốc hoặc chạy build.
- Bằng chứng: kiểm tra Markdown/local paths và `git diff --check`; không chạy test app vì chỉ sửa tài liệu. README và tài liệu đã có trên main ở commit `5d67d3d`. Task kế tiếp về kỹ thuật vẫn là T02/rá soát T01.

### T22 — Apple Watch client

**P1 cho G3 · TODO · phụ thuộc T02–T07/T09 và iPhone T17; cần Mac/Xcode/Apple Watch thật.**

- Cách làm: watchOS app dùng contract/identity và quyền account đã nghiệm thu, chọn nguồn ghi chính, snapshot và lệnh Start/Pause/Resume/Finish có operation ID/session ID. Ghi offline trên đồng hồ nếu phạm vi được chốt; truyền lại khi kết nối mà không nhập GPS từ hai nguồn vào cùng tuyến.
- Xong khi: iPhone–Apple Watch thật xử lý được ghi/điều khiển, mất kết nối, reboot, lệnh trễ, đổi account, hết quyền và xóa; một phiên chỉ có một owner, không tự Pause do timeout. Không lộ nhật ký Family và không nhân đôi buổi sau retry.
- Bằng chứng: build/test watchOS, trace trên thiết bị, phiên bản OS/model, pin và phát hành qua kênh Apple phù hợp. Simulator không thay chứng cứ phần cứng; quyền dùng chung với Android phải kiểm thử qua backend thật.

## 6. Mẫu ghi tiến độ/bằng chứng cho từng lượt

Mỗi task đang làm cần một bản ghi ngắn theo mẫu này, thêm vào mục 8 hoặc dẫn tới report cụ thể:

```text
Task ID:
Trạng thái trước → sau:
Source commit / working tree:
Thay đổi và lý do:
Files/API/schema tác động:
Lệnh kiểm tra đã chạy + kết quả:
Kiểm tra chưa chạy / vì sao:
Migration/compatibility và rủi ro:
Blocker / bên cần cung cấp:
Tiêu chí DONE còn thiếu:
Task tiếp theo (ID):
```

Mỗi lỗi mới thêm vào task tương ứng với bước tái hiện, mong đợi, thực tế và test hồi quy; chỉ tạo task mới có ID tiếp theo khi không thuộc task sẵn có. Không xóa task cũ để làm đẹp phần trăm tiến độ. Khi code thay đổi làm bằng chứng cũ hết giá trị, mở lại task hoặc ghi rõ phạm vi cần chạy lại.

## 7. Quyết định / nguồn lực chưa chốt

| ID | Cần chốt | Cách tiến hành trước khi chốt |
|---|---|---|
| D01 | G2: wearable đầu tiên là Wear OS hay hãng khác; standalone hay remote điều khiển | Chưa chốt hãng. Làm contract/adapter giả, không chọn API hãng và không hứa hỗ trợ mọi thiết bị. Nếu chọn Wear OS, phát hành qua Play sau khi nghiệm thu store/watch; hãng khác dùng kênh phù hợp. |
| D02 | G2/G3: cloud sync workout/metadata; media cloud có hay không, quota/Wi-Fi/retention/chi phí | G1 giữ nhật ký/media trên phone. Thiết kế metadata và blob contract; không upload tự động/bật dịch vụ tính phí. T08 vẫn mở tới khi phạm vi được chốt và nghiệm thu tương ứng. |
| D03 | Canonical identity, conflict/handoff và minimum client version | T02 đề xuất có test vectors; ghi quyết định trước T03/T04 migration. Không tự merge account hoặc GPS stream. |
| D04 | Firebase/Meta/Play account, app ID/key/SKU/deploy quyền | Giữ T10 BLOCKED; tiếp tục core và emulator. Không đổi production ID/key/SKU đã phát hành khi không được yêu cầu. |
| D05 | macOS/Xcode, iPhone/watch và Android tham chiếu | Làm source/host conformance trước; ghi test thực chưa chạy. |
| D06 | Operator/contact/market/age, Lifetime sau xóa, retention và pháp lý | Giữ draft, không publish placeholder hoặc coi đây là ý kiến pháp lý đã duyệt. |
| D07 | **Đã chốt 30/12/2026:** G1 Android phone trên Google Play → G2 wearable → G3 iPhone + Apple Watch | Mỗi cổng có checklist mục 0.3; G1 không bị chặn bởi T02–T04/T06–T09/T16–T17/T22. Các task đó vẫn mở, không được gọi DONE hoặc quảng bá khi chưa nghiệm thu. G1 không hứa đồng bộ nhật ký/đổi máy. |
| D08 | Apple Developer/App Store Connect, signing/StoreKit sandbox và quyền phát hành iOS | Chuẩn bị adapter/test contract cục bộ; không tạo account trả phí/ký/phát hành khi chưa có cấu hình và quyền chủ app. |

Chỉ hỏi user thông tin thực sự chặn bước kế tiếp; không yêu cầu cung cấp mật khẩu, OTP hay thông tin thẻ. Quyết định kỹ thuật thuận nghịch trong phạm vi task có thể tự làm và ghi lại.

## 8. Nhật ký kế hoạch

| Ngày | Task / thay đổi | Bằng chứng / bước tiếp |
|---|---|---|
| 29/12/2026 | Lập v1 sau review kiến trúc, baseline `d1bce68`. Ghi rõ core reuse khác data sync; ưu tiên hợp đồng và identity trước cloud/wear/iOS. | Chỉ thay tài liệu/chỉ dẫn, không build/deploy. Lượt tiếp theo: T02 và phần rà source T01; các build/service vẫn chờ điều kiện nêu trên. |
| 29/12/2026 | T21 DONE: README thành trang giới thiệu sản phẩm; tài liệu kỹ thuật chuyển sang DEVELOPMENT, có bản lưu lịch sử. Đây là đổi phạm vi theo yêu cầu user, không thay thứ tự core/sync. | Kiểm tra link/ảnh nội bộ và diff; không build/deploy. Chưa commit/push. Tiếp theo T02 và phần rà T01. |
| 30/12/2026 | T20 vẫn BLOCKED: bổ sung bảng đã làm/chưa làm cho T01–T21, thống kê trạng thái và cổng R1–R6. D07 ghi rõ không tự bỏ task khỏi điều kiện hoàn tất; thêm D08 cho phát hành iOS. T21 xác nhận đã ở main qua `5d67d3d`. | Chỉ thay tài liệu/chỉ dẫn; kiểm tra task IDs/status/count/checklist/links và diff. Không build/deploy. User đã yêu cầu push main. Tiếp theo T02 và phần rà T01. |

| 30/12/2026 | T14: rà nguồn vị trí và sửa retry/provider recovery của TrackingService; fused location còn chưa triển khai. | Kotlin syntax/diff checks; chưa compile hoặc test thiết bị, không build APK. Tiếp theo thiết kế adapter hợp nhất và replay/thiết bị phục hồi GPS. |

| 30/12/2026 | T14 vẫn IN_PROGRESS: theo yêu cầu mới, triển khai Fused Location + GPS dự phòng cho preview/service, tách vị trí hiển thị khỏi route, tween/follow/accuracy/stale và bỏ rebuild hình học khi route không đổi. Cập nhật inventory/privacy drafts. | 12 JVM pure policy tests và 23 Rust session tests pass; PSI 75/0; MapLibre API inspection và diff check. Không APK/Gradle build, chưa SDK/device; xem GPS_LOCATION_REVIEW. Tiếp theo compile/device T01/T14 khi user yêu cầu build, backlog nền tảng T02 vẫn chưa DONE. |

| 30/12/2026 | T13 giữ CODE_READY: user điều chỉnh yêu cầu thành chọn Tuần/Tháng; giữ tháng, thêm tuần ảnh lớn 2 cột, lưu preference, summary/recap theo kỳ, thumbnail tuần rõ hơn. Tài nguyên HTML gốc không sửa. | 6 JVM geometry + 11 Rust analytics tests pass; PSI 77/0 và kiểm tra tài nguyên tĩnh; chưa compile/UI/device, không build APK. Tiếp theo nghiệm thu T13 khi build được yêu cầu; T02 vẫn trong backlog nền tảng. |

| 30/12/2026 | T13 giữ CODE_READY: Thông báo giọng nói đổi thành hàng chevron như settings khác; bấm mở dialog có ON/OFF và Thử giọng, thay yêu cầu switch trực tiếp trước đây. | PSI/call sites/resource/diff checks; UI test cập nhật nhưng chưa chạy, chưa compile/device, không build APK. Tiếp theo nghiệm thu bật/tắt/persist hai màn và thử giọng khi build được yêu cầu. |

| 30/12/2026 | T13 giữ CODE_READY: bỏ mục Widget màn hình chính khỏi Cá nhân, dọn callback pin-widget của mục đã bỏ. | Kiểm tra tĩnh/call sites/diff; chưa compile/device, không build APK. Tiếp theo tiếp tục review UI và nghiệm thu khi user yêu cầu build. |

| 30/12/2026 | T13 giữ CODE_READY: toàn bộ UI do Kinetra sở hữu cho phép screenshot/screen recording; bỏ secure flags ở Story/Recap/Export, video review/viewer dùng TextureView. | Rà secure flags/capture callbacks và XML/PSI/reference/diff; chưa compile/chụp/quay trên thiết bị, không build APK. Tiếp theo T13 nghiệm thu capture thật khi user yêu cầu build. |

| 30/12/2026 | T13 giữ CODE_READY: gọn popup hồ sơ, bỏ note/label tên, icon sửa chồng góc avatar thay nút đổi ảnh chữ. | Kiểm tra cú pháp/XML/resource tĩnh; chưa compile/UI/device, không build APK. Tiếp theo nghiệm thu avatar picker/save/name/IME/theme theo T13 khi user yêu cầu build. |

| 30/12/2026 | User yêu cầu build APK: build debug tích lũy pass; sửa Gradle Properties import và Firebase BoM compatibility, cập nhật build report/inventory. T01/T13 vẫn CODE_READY, T14 IN_PROGRESS; không đổi NOT_READY. | APK chuẩn 61.482.801 byte, SHA-256 fa035a28eb10cd5ceefe58ec27a48475261ae24609cc98be1fdf434a35b8e8b0; signing/alignment pass. Chưa unit/Compose/lint/device, không install/push/deploy. Tiếp theo T01/T13/T14 nghiệm thu runtime và backlog T02. |

| 30/12/2026 | T13 giữ CODE_READY: sau APK, chỉnh Audio lần tiếp theo theo screenshot: icon bật/tắt thay subtitle; action Bật/Tắt thay Xong; icon micro thử TTS; hướng dẫn mỗi kilomet và xuống dòng đạp xe. | PSI 77/0, XML/VI–EN/reference/diff; UI test cập nhật chưa chạy; chưa compile/build/device. Tiếp theo tiếp tục review, chờ user yêu cầu build tích lũy mới. |

| 30/12/2026 | T13 giữ CODE_READY: gọn Cá nhân, badge VI/EN ở header, 2 lựa chọn ngôn ngữ không hint/system; bỏ Thiết lập/appearance selector, default system nội bộ giữ đến khi chọn. | PSI 77/0 và static resources/call sites/diff; chưa compile/device, không build APK. APK fa035a28… vẫn là bản trước lượt sửa. Tiếp theo tiếp tục review, chờ build tích lũy mới và nghiệm thu T13. |

| 30/12/2026 | T13 giữ CODE_READY: thêm icon chuông ngoài cùng phải Cá nhân và dùng chung cửa vào thông báo với Home, tạm là empty popup cho nội dung tương lai. | Kiểm tra tĩnh PSI/XML/reference/diff; chưa compile/device, không build APK. Feed/push thông báo cập nhật/giải chạy chưa làm. Tiếp theo tiếp tục review và nghiệm thu layout/header khi user yêu cầu build. |

| 30/12/2026 | T13 giữ CODE_READY: gửi HTML notification thu gọn/mở rộng/lock screen trước; bỏ hoàn toàn option riêng tư và nhánh ẩn chỉ số Android, khai báo PUBLIC. Layout native mới chưa triển khai. | HTML render desktop/mobile + static JS/assets; Kotlin PSI 77/0 và resource/call-site/diff; không compile/build/device. Chưa kết luận vì sao lock screen máy user ẩn. Tiếp theo nhận góp ý HTML và triển khai/nghiệm thu native notification theo T13/T14. |

| 30/12/2026 | T13 giữ CODE_READY: sửa HTML notification theo góp ý, bỏ header/trùng GPS, logo gốc, nhãn Đang tập/Tạm dừng/Đã hoàn thành. | JS/HTML/brand-path checks và render desktop tối/GPS yếu; không native/compile/APK. Tiếp theo user review mẫu và triển khai layout native sau góp ý. |

| 30/12/2026 | User chốt mẫu và yêu cầu đưa notification vào app: native compact/expanded/completed, Chronometer thật, metrics Rust, hành động an toàn, mở session và Settings khi bị chặn. T13 giữ CODE_READY, T14 IN_PROGRESS. | 8 JVM policy + 23 Rust session tests pass; PSI 81/0, XML/EN–VI/refs/RemoteViews bounds/API checks. 3 SDK tests mới chưa chạy, chưa compile/device; không APK/push/deploy. Tiếp theo nghiệm thu Android theo T01/T13/T14 khi user yêu cầu build, release vẫn NOT_READY. |

| 30/12/2026 | Hoàn tất lượt notification native và build APK tích lũy theo yêu cầu user. T13 CODE_READY/T14 IN_PROGRESS, release NOT_READY. | AssembleDebug pass 56s; 11 Android JVM tests pass (8 policy + 3 Robolectric SDK35/RemoteViews); signature/zipalign16KiB pass. APK 61.498.387 byte, SHA256 9f3f2501…443d70e. Xem docs/BUILD_REPORT.md. Chưa cài/nghiệm thu điện thoại, lock screen/OEM và background; không commit/push. |

| 30/12/2026 | User yêu cầu commit/push toàn bộ thay đổi tích lũy lên main: GPS, Calendar, UI/media/audio/profile và native workout notifications cùng tài liệu/resource. | APK và 11 notification JVM tests đã pass như BUILD_REPORT; diff whitespace pass. Giữ các cổng nghiệm thu/device chưa hoàn tất; không đưa APK/cache vào Git. |

| 30/12/2026 | T13 CODE_READY: thay launcher/round icon app bằng Official_logo.svg do user cung cấp (nội dung PNG1024), giữ nguyên ảnh gốc; thêm adaptive icon Android26+ với inset an toàn và fallback. | SHA256 ảnh resource trùng file gốc; XML parse/reference và diff check pass. Chưa compile/build hoặc kiểm tra launcher trên điện thoại; APK hiện tại chưa chứa logo mới. Icon nhỏ notification đơn sắc và wordmark chia sẻ là tài nguyên riêng, chưa thay trong lượt launcher này. |

| 30/12/2026 | Build APK logo mới theo yêu cầu user, T13 giữ CODE_READY. | AssembleDebug pass 11s; signature v2/zipalign16KiB/aapt launcher reference pass. APK 62.051.232 byte, SHA256 e3a31832…24af3ba0; xem BUILD_REPORT. Chưa kiểm tra launcher trên điện thoại, không commit/push. |

| 30/12/2026 | T13 CODE_READY: rà logo toàn bộ runtime: Cá nhân, đăng nhập, Share/Recap/Story canvas, widget dùng official_logo nguyên hình; icon nhỏ tracking/export/offline dùng cùng silhouette alpha đơn sắc từ logo mới (Android yêu cầu). VI/EN chữ nét mảnh cùng nền/kích thước RoundAction, nhấn đổi trực tiếp ngôn ngữ đối diện, bỏ popup. | XML/diff và Kotlin PSI checks; runtime không còn reference kinetra_mark/kinetra_wordmark cũ (giữ resources gốc). Chưa compile/build/device lượt này; APK 15:11 chưa gồm các sửa này. Tiếp theo kiểm tra kích thước logo/notification và locale trên thiết bị khi user yêu cầu build. |

| 30/12/2026 | T13 CODE_READY: thay biểu tượng sóng ở nút giữa navigation bằng icon_logo.svg user cung cấp (PNG1024 thực tế), dùng Image nguyên màu, không tint; giữ circular hit target/ripple và callback mở buổi tập. | Resource byte-identical file gốc, diff và Kotlin syntax checks; chưa compile/build/device. Không thay launcher bằng icon navigation này. |

| 30/12/2026 | T13 CODE_READY: nút chụp ảnh viền xanh #1263FA mỏng 2dp; Live có gallery khoảnh khắc sau xác nhận capture, xem ảnh/phát video/đi tới ảnh tiếp trước ngay khi tập hoặc pause; xóa có xác nhận, đóng player trước xóa, kiểm tra active session/owner tại Rust transaction, bỏ metadata/story layout/cover và xóa file Android. Khóa controls ẩn gallery; không gửi pause/finish khi xem. | 15 journal + 23 session Rust tests pass, bao gồm xóa photo/video recording/paused, pending/saved/foreign-session/owner rejection; Kotlin PSI81/0 và XML/VI–EN/diff pass. Chưa sinh binding mới/compile Android/build/device. Cần thử capture→gallery/video→delete khi GPS nền, locked, hết quyền, màn nhỏ và file cleanup lỗi; release NOT_READY. |

| 30/12/2026 | T13/T14: user xác nhận drawer hoạt động nhưng keyguard không hiện. Thêm publicVersion chuẩn Android cùng thông tin và action; kênh mới DEFAULT không âm/rung, giữ ID tracking và cấu hình kênh cũ. Cảnh báo LOW/MIN có thể bị máy ẩn lock screen, dẫn vào channel Settings. | Kotlin PSI/XML/diff checks; SDK test publicVersion được bổ sung chưa chạy. Chưa xác định OEM/model/settings, đang chờ user; không khẳng định sửa được cấu hình khóa của máy. Chưa compile/build/device; T13 CODE_READY/T14 IN_PROGRESS. |

| 30/12/2026 | T13 CODE_READY: theo user duyệt, bỏ icon bộ môn khỏi compact/expanded workout notification ở mọi trạng thái, giữ tên môn và icon app; publicVersion/fallback chuẩn vốn không có icon bộ môn. Gỡ bitmap cache/render và khoảng trống icon thừa. | XML/Kotlin syntax/diff và reference checks; chưa compile/build/device lượt này. Icon bộ môn trong app giữ nguyên. |

| 30/12/2026 | Theo user chốt: triển khai BodyProfile sau login/quyền, đủ4mục hoặc skip; Cá nhân chỉnh/xóa; limits/error đỏ theo Rust; schema6/owner isolation và calo vận động model1 snapshot57kg hoặc cân nặng thật. Build APK tích lũy luôn theo yêu cầu. T05 IN_PROGRESS/T13 CODE_READY, release NOT_READY. | 65 Rust tests pass;14 Android/JVM pass (form3 +notice11), Android/host+ARM64/x86_64 Rust/UniFFI compile+assemble pass; signature v2/zipalign16KiB pass. APK65.585.915byte, SHA256316f12f5…ba67cd4, xem BUILD_REPORT/BODY_PROFILE_REVIEW. Chưa phone/OEM/keyguard/permissions/upgrade thật; không commit/push. Tiếp theo user cài thử, ưu tiên body onboarding/IME và GPS/media/lockscreen trên máy. |

| 30/12/2026 | T13 CODE_READY: theo user review icon nút giữa, tách nền xanh/trắng bằng imagegen, asset glyph alpha trong suốt; nền nút dùng surface đồng bộ thanh navigation, nét tint theo theme/selected; giữ circle ripple/hit target/callback. Gốc icon_logo.svg giữ nguyên. | Kiểm tra alpha, render browser glyph đen trên nền trắng sạch (/tmp/kinetra-glyph-inspect.png) và Kotlin PSI83/0/diff; chưa compile/build/device. APK15:54 chưa gồm sửa này. |

| 30/12/2026 | User yêu cầu commit/push main: body profile/calorie model1, live media, logo toàn app/status bar, VI/EN toggle, notification lockscreen/bỏ icon môn và glyph navigation tách nền cùng tài liệu. | APK15:54/65Rust+14Android tests là bằng chứng cho phần trước glyph; glyph mới chỉ PSI83/0, alpha/render/diff pass, chưa compile/build. Giữ T05 IN_PROGRESS/T13 CODE_READY/T14 IN_PROGRESS/release NOT_READY. Không đưa APK/cache vào Git. |

| 30/12/2026 | D07 đổi phạm vi phát hành theo user: G1 Android phone có thể tải từ Google Play, G2 wearable, G3 iPhone + Apple Watch. Thêm T22; T20 chia biên bản/cổng riêng, giữ backlog sync và đa nền tảng mở. | Chỉ cập nhật kế hoạch từ source `b51a3fd` và đối chiếu tài liệu Play hiện hành; G1 NOT_READY. Chưa compile/test/build/AAB/device/Play upload trong lượt này. Việc kế tiếp: T01/T13–T15 rà phone, T10–T12/T18–T19 chuẩn bị Play; build tích lũy khi user yêu cầu. |

| 30/12/2026 | User tập trung G1: chia G1 thành 10 bước thực thi dùng lại T01/T05/T10–T15/T18–T20, giữ T21 DONE và G2/G3 mở. | Chỉ đối chiếu kế hoạch, source Gradle/manifest và báo cáo cũ; chưa compile/test/build/deploy. G1 vẫn NOT_READY, T10 BLOCKED vì cấu hình/quyền dịch vụ. Bước tiếp theo có thể tự làm: rà T01/T05 và kiểm tra tĩnh T13–T15; build tích lũy chờ user yêu cầu. |

| 30/12/2026 | User nhắc luồng đăng nhập: tách T10 trong checklist G1 thành bước Firebase Authentication Google/Facebook và bước Play/backend, tổng 11 bước. | Đã đối chiếu source `AccountStore.kt` có FirebaseAuth, Google Credential Manager và Facebook SDK; chưa cấu hình Firebase/Meta thật hoặc login thiết bị. T10 giữ BLOCKED, T12 CODE_READY. Tiếp theo rà source T01/T05; chủ app chốt app ID/Firebase/Meta khi tới bước 5. |
| 30/12/2026 | User yêu cầu bắt đầu T01–T05, build APK và cài Pixel 9a: thêm draft contract, wire v1 fixture/tests, policy offer offline Rust/FFI; sửa 2 lint errors về quyền GPS và style API27. | Rust 70/70, Android/JVM 88/88, lint 0 error/185 warning, APK debug hash `fadffcdf…32b703` ký/căn chỉnh pass; `adb install -r` Success và MainActivity cold launch OK. Cài mới, chưa kiểm tra nâng cấp DB/login/provider/GPS/media thực; T01 CODE_READY, T02–T05 IN_PROGRESS, G1 NOT_READY. Xem BUILD_REPORT/CORE_CONTRACT; không commit/push. |
| 30/12/2026 | User báo lần đầu VI→EN chớp/về Home và yêu cầu quy tắc luôn thêm debug logs, debug APK có nơi lưu/trích xuất. Đã thêm quy tắc AGENTS, log riêng account/không backup/rotation, mục chia sẻ log chỉ ở debug; giữ đích Profile qua locale relaunch/remount. | Android event log có `wm_relaunch_resume_activity` + destroy/create MainActivity gần thời điểm đổi locale. Source/XML/diff kiểm tra tĩnh; chưa compile/test/build/cài lại theo quy tắc build tích lũy. T01/T13 IN_PROGRESS; cần chạy lại trên Pixel 9a khi user yêu cầu build, G1 NOT_READY. |
| 30/12/2026 | User yêu cầu build tích lũy, xóa app cũ và cài mới Pixel 9a để tự test VI→EN. | `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` pass; 88/88 JVM tests, lint 0 lỗi/190 cảnh báo, APK SHA-256 `8e63de85…fe339` ký v2/zipalign pass. `adb uninstall` và `adb install` đều Success; package hiện diện. Chưa tự chạy UI/test locale, chưa kiểm tra nâng cấp dữ liệu vì đã gỡ app cũ. T01/T13 IN_PROGRESS, G1 NOT_READY; xem BUILD_REPORT. |
| 30/12/2026 | User test APK mới: lần đầu VI→EN còn nháy, không còn về Home. Đọc trace debug và Android event log trên máy; sửa manifest MainActivity thêm `screenLayout` và ghi mask vào trace. | Lần đầu `main_destroyed configuration=true`/`main_created restored=true`, `wm_relaunch_resume_activity` mask hex `2104`; manifest APK chỉ `2004`, thiếu `0100` screenLayout. Hai lần đổi sau không relaunch. Source/XML/diff kiểm tra tĩnh, chưa compile/build/cài sửa mới. T01/T13 IN_PROGRESS, G1 NOT_READY; xem LANGUAGE_FLICKER_FIX. |
| 30/12/2026 | User yêu cầu build lại, xóa app trên máy và cài mới để tự test lần đổi VI→EN đầu tiên. | `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` pass, 88/88 JVM tests, lint 0 lỗi/190 cảnh báo; APK SHA-256 `ce619b65…e8008b8` ký v2/zipalign pass, manifest `MainActivity.configChanges=0x2104`. Uninstall/install Pixel 9a đều Success, firstInstallTime 22:48:15. Chưa mở UI sau cài; chờ user test, T01/T13 IN_PROGRESS, G1 NOT_READY. |
| 30/12/2026 | User xác nhận APK 22:48 đổi ngôn ngữ đã ổn và hỏi T01–T05 đã xong chưa. | Trace trên Pixel 9a ghi VI→EN/EN→VI qua `activity_configuration`, không destroy/create hoặc relaunch mới; chấp nhận riêng lỗi nháy. T01 còn nâng cấp DB cũ/account isolation/device cases; T02 draft contract, T03 canonical owner/migration, T04 typed payload/conformance, T05 rà nghiệp vụ Rust/FFI còn mở. T01–T05 vẫn IN_PROGRESS, G1 NOT_READY; không build lượt này. |
