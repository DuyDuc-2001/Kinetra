# Kinetra — kế hoạch thực thi và nghiệm thu

**Phiên bản 2 · cập nhật 30/12/2026 · baseline code `d1bce68` · README đã ở main qua `5d67d3d`**

Đây là backlog và quy trình làm việc chính cho các lượt tiếp theo. Mục tiêu: hoàn thiện Android hiện có, chuẩn bị đúng nền tảng Rust dùng chung và đồng bộ với iOS/wearable, rồi nghiệm thu trước phát hành. Không coi việc dùng cùng Rust là đã có đồng bộ dữ liệu.

## 0. Bảng công việc và điều kiện release

**Trạng thái hiện tại: NOT_READY — chưa đủ điều kiện release.**

Theo yêu cầu user ngày 30/12/2026, file này là checklist nghiệm thu cuối cùng: hoàn tất các mục bắt buộc trong file thì mới chuyển sang phát hành. Đây là một backlog duy nhất; không tạo thêm danh sách độc lập có trạng thái khác.

### 0.1 Những gì đã làm được

Bảng này ghi phần đã có source hoặc bằng chứng cục bộ. Nó **không** thay thế checkbox nghiệm thu ở mục 0.2.

| Đã làm | Bằng chứng / giới hạn hiện tại | Task nghiệm thu |
|---|---|---|
| Lõi Rust ghi buổi tập, GPS/metrics/split, lưu SQLite và recovery | Có host tests; chưa đủ trace thực địa/Android ABI cho source mới | T01, T14 |
| Tổng hợp Home/Thống kê/Calendar/widget và quy tắc timezone chung trong Rust | Có API/model và test analytics; Android nối API chưa compile | T01, T05, T13 |
| Camera/video, Calendar/album, Story/Share/Recap/widget | Có source và các bản build trước; phải chạy lại toàn luồng trên source hiện tại | T13 |
| Map online/sáng-tối, preview GPS, ảnh tuyến lưu và quản lý vùng offline nhỏ | Có source; chưa nghiệm thu đầy đủ native offline trên thiết bị | T13, T15 |
| VI/EN, avatar/tên, một nút Start, switch giọng và các sửa UI đã review | Có source; còn xác nhận layout/locale/IME trên thiết bị | T13 |
| Google/Facebook sign-in/link/re-auth, namespace account, guest adoption và chuyển tiến trình | Có source; 5 routing tests đã viết nhưng chưa chạy; chưa login thật | T01, T10, T12 |
| Trial server và authoritative trial trong Rust | Có test; identity thật và reinstall/cross-device chưa nghiệm thu | T03, T10, T11 |
| Play Billing cho 5 SKU, verify/ack/restore, đổi gói và xử lý payment states | Có source/test backend; chưa sandbox thực hoặc cấu hình Play | T10, T11 |
| Family 4 người, lời mời/rời/giải thể và account deletion/retry/fence | Có source/test; mất response xóa và cleanup client còn phải giải quyết/kiểm chứng end-to-end | T12 |
| Test cục bộ | 55 Rust host tests; 36 backend tests ở chế độ double và 37/37 khi chạy Firestore emulator. Auth/Play là mock | T01, T10–T15; không phải chứng cứ SDK thật |
| Inventory và privacy/terms bản nháp | Có danh mục source/lockfile và draft VI/EN; chưa resolve/duyệt release | T18 |
| README giới thiệu sản phẩm; hướng dẫn kỹ thuật và bản lưu riêng | Đã kiểm tra link/ảnh, có trong commit `5d67d3d` | T21 DONE |
| Backlog/cách làm/tiêu chí nghiệm thu | File này + AGENTS.md; phải tiếp tục cập nhật mỗi lượt | T20 đang BLOCKED |

Chưa có: workout sync/outbox/inbox/conflict engine, canonical identity xuyên thiết bị, client iOS/wearable đã kiểm thử, StoreKit hoặc dịch vụ thương mại production đã nghiệm thu. `syncAccount` không phải sync nhật ký. Đã viết code không được diễn đạt thành các phần này đã chạy thật.

### 0.2 Checklist nghiệm thu — chỉ tick khi DONE

Cột “đã có” mô tả tiến độ, cột “còn thiếu” là phần phải hoàn thành. Các tiêu chí chi tiết ở mục 5 vẫn bắt buộc.

| Xong | ID | Công việc | Trạng thái | Đã có / còn thiếu trước DONE |
|---|---|---|---|---|
| [ ] | T01 | Baseline Android | CODE_READY | Source/static checks; còn compile, binding/native ABI, Kotlin/Compose/routing tests và upgrade data |
| [ ] | T02 | Contract core/đa nền tảng | TODO | Còn mapping model/API, quy tắc dữ liệu và quyết định kiến trúc có test vectors |
| [ ] | T03 | Canonical identity/migration | TODO | Có namespace Android; chưa owner mapping xuyên thiết bị và migration được kiểm chứng |
| [ ] | T04 | Wire models/versioning | TODO | Có model cục bộ; chưa protocol versioned và conformance vectors |
| [ ] | T05 | Nghiệp vụ dùng chung Rust | IN_PROGRESS | Analytics/Calendar đã chuyển; còn logic trùng và hồi quy adapter |
| [ ] | T06 | Outbox/inbox offline | TODO | Chưa có engine bền vững/dedupe/ack/cursor/replay |
| [ ] | T07 | Backend sync nhật ký | TODO | Backend commerce đã có; chưa API sync/paging/owner rules/hội tụ hai client |
| [ ] | T08 | Media sync có lựa chọn | TODO | Media local đã có; còn chốt phạm vi/quota và resume/consent/cloud blob lifecycle |
| [ ] | T09 | Conflict/xóa đa thiết bị | TODO | Chưa quy tắc conflict/tombstone/watermark/full-resync được kiểm thử |
| [ ] | T10 | Cấu hình dịch vụ thật | BLOCKED | Chờ tài khoản, cấu hình, quyền từ chủ app; chưa test provider/store thật |
| [ ] | T11 | Trial/billing/quyền | CODE_READY | Source/backend tests; còn sandbox 5 gói, vòng đời và quyền đa client |
| [ ] | T12 | Account/Family/deletion | CODE_READY | Source/emulator tests; còn namespace/SDK/process/deletion end-to-end và chính sách Lifetime |
| [ ] | T13 | UI/toàn bộ luồng Android | CODE_READY | Source có; còn hồi quy UI, media, quyền và SDK trên build mới |
| [ ] | T14 | GPS/recovery thực địa | IN_PROGRESS | Core replay pass; còn trace 3 môn, tắt màn hình, mất tín hiệu/process và đo sai số |
| [ ] | T15 | Offline map | CODE_READY | Vùng nhỏ có source; còn airplane mode/resume/quota/native namespace trên thiết bị |
| [ ] | T16 | Wearable vertical slice | TODO | Chưa chọn/kiểm thử client đồng hồ thật và session ownership giữa thiết bị |
| [ ] | T17 | iOS/Swift/StoreKit | TODO | Chưa Swift bindings/client/Xcode/device/store adapter được nghiệm thu |
| [ ] | T18 | Privacy/Lifetime/licenses | CODE_READY | Draft/source inventory có; còn quyết định chủ app, URL và SBOM/notices đã duyệt |
| [ ] | T19 | Benchmark/vận hành | TODO | Còn đo Android, giám sát/cost/backup/runbook và kiểm chứng production thích hợp |
| [ ] | T20 | Release candidate/nghiệm thu cuối | BLOCKED | Chờ toàn bộ cổng dưới đây và chủ app duyệt bản phát hành |
| [x] | T21 | README/tài liệu phát triển | DONE | Đã tách trang sản phẩm và kỹ thuật; kiểm tra links/assets, commit `5d67d3d` |

**Tổng tại 30/12/2026:** 1 DONE, 6 CODE_READY, 2 IN_PROGRESS, 10 TODO, 2 BLOCKED. Đây là số task đã nghiệm thu, **không phải phần trăm code đã triển khai**.

### 0.3 Cổng hoàn tất file = sẵn sàng phát hành

- [ ] **R1 — Phạm vi rõ:** các quyết định D01–D08 có kết luận, người chốt và phạm vi áp dụng; không còn placeholder hoặc quyết định sản phẩm bị tự suy diễn.
- [ ] **R2 — Triển khai và nghiệm thu:** T01–T19 và T21 đều DONE với bằng chứng theo task, không dùng CODE_READY/skip/mock để thay bước bắt buộc.
- [ ] **R3 — Đa nền tảng:** contract/identity/sync/conflict đạt; Android–iOS và phone–wearable thuộc phạm vi đã chốt được kiểm thử thật theo T16/T17. Không quảng bá thêm hãng/OS ngoài thiết bị đã nghiệm thu.
- [ ] **R4 — Chất lượng và riêng tư:** không còn lỗi P0/P1 đã biết về mất phiên/dữ liệu, lộ account, ghi sai giao dịch hoặc xóa/khôi phục sai; regression, migration và benchmark gắn với release candidate hiện tại.
- [ ] **R5 — Dịch vụ/pháp lý/store:** môi trường phát hành đã cấu hình và kiểm chứng, quyền/chi phí được chủ app đồng ý, policy/terms/URLs/license/notices đạt T18, billing sandbox/RTDN/deletion jobs và monitoring đạt.
- [ ] **R6 — Bản bàn giao:** T20 DONE; có source SHA, version, schema/protocol, artifact hash, signing/app IDs, báo cáo và duyệt phát hành của chủ app. Build/upload/publish theo quyền user cấp, không thực hiện chỉ vì đã tick bảng.

Chỉ đổi dòng đầu mục 0 thành **RELEASE_READY** khi R1–R6 đều đạt. Nếu một bằng chứng mất hiệu lực do sửa code hoặc thay cấu hình, mở lại task/cổng tương ứng.

**Không tự thu hẹp “hoàn tất file”:** T16/T17 không được bỏ qua chỉ vì plan gốc từng đặt sau V1. Nếu user muốn Android V1 ra trước, phải ghi rõ quyết định đổi phạm vi và danh sách chuyển sang đợt sau, duyệt checklist của riêng Android V1; không gọi toàn bộ file hiện tại đã xong. Tương tự, media cloud/gói tỉnh-thành chỉ thay phạm vi qua quyết định được ghi nhận, không tự gắn DONE vì chưa làm.

Checklist hoàn tất là cổng bàn giao release; thao tác store thực tế vẫn cần tài khoản/quyền và bản duyệt rõ. Không tự kích hoạt build trong lúc các cổng còn mở.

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
- GPS preview có ở màn chuẩn bị. Nút Start lớn bắt đầu buổi; nút giữa thanh điều hướng chỉ điều hướng. Ripple/vùng chạm theo hình nút.
- Bản đồ theo theme, attribution qua ⓘ với nội dung truy cập được; không xóa nghĩa vụ attribution. Phiên đã lưu dùng ảnh chụp đoạn tuyến, không tải renderer online khi duyệt lịch sử.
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
| Android account/billing/UI mới | Kotlin parse/XML/VI-EN/API inspection; đã viết 5 routing tests | Chưa compile/chạy Kotlin/Compose/routing tests và chưa có APK cho các thay đổi này. |
| Android đã phát cho user | APK debug gần nhất trong báo cáo build là 11:01 ngày 29/12 | Không chứa toàn bộ source main mới. Không dùng kết quả thử APK cũ để nghiệm thu code mới. |
| Cross-platform | Core Rust qua UniFFI, deviceId/sequence/bootId/revision cục bộ | Chưa có iOS/Wear app, workout sync/outbox/inbox, protocol xung đột hoặc StoreKit. `syncAccount` hiện chỉ đồng bộ quyền/trial, không đồng bộ nhật ký. |
| Tài khoản trên máy | Namespace Android riêng, guest adoption, process restart có kiểm soát | Core vẫn dùng `local-owner` trong từng DB; chưa có canonical account ID xuyên thiết bị, cloud backup hoặc gộp hai account đã tồn tại. |

Baseline chỉ là tình trạng ban đầu của kế hoạch, không đánh dấu các task dưới đây là DONE.

## 4. Thứ tự thực thi và các cổng nghiệm thu

1. **Làm ngay không cần tài khoản dịch vụ:** T01 (rà hợp đồng/khả năng compile tĩnh), T02–T05 (thiết kế và test nền tảng dùng chung), song song phần source của T12–T15.
2. **Khi user yêu cầu build:** hoàn tất T01 và T13; sửa các lỗi compile/integration trước khi triển khai migration lên dữ liệu thật.
3. **Sau khi contract được chốt:** T06–T09, test mô phỏng/emulator trước, không cần deploy để viết engine đồng bộ.
4. **Khi user cấp cấu hình/quyền:** T10–T12 và phần service thật của T06/T07; nghiệm thu sandbox trước production.
5. **Client nền tảng:** T16/T17 chạy vertical slice dùng cùng contract. Plan sản phẩm gốc là Android-first, nhưng yêu cầu 30/12 dùng checklist hoàn tất trước release: không tự bỏ các client này khỏi bảng nghiệm thu. Nếu muốn phát Android sớm hơn, xử lý quyết định phạm vi D07 trước.
6. **Phát hành:** hoàn tất T18/T19 rồi T20 theo R1–R6 ở mục 0.3. Không gọi sync-ready chỉ từ mô phỏng, hoặc gọi toàn bộ kế hoạch release-ready khi còn task bắt buộc chưa DONE.

### Điều kiện để nói “đã sync đa thiết bị”

Cùng tài khoản, hai client độc lập có thể ghi offline, truyền lại khi có kết nối, nhận cùng kết quả sau retry/out-of-order và sau xóa; không trùng phiên, không lẫn chủ dữ liệu, không cộng hai tuyến GPS vào nhau. Có build/client và trace kiểm thử thực, không chỉ sơ đồ hoặc Rust models. Chỉ backend emulator + hai client mô phỏng thì gọi là protocol/engine verified, chưa gọi iOS/Wear verified.

## 5. Backlog chi tiết

### T01 — Kiểm chứng baseline Android mới

**Ưu tiên P0 · CODE_READY · không phụ thuộc dịch vụ; phần build chờ user.**

- Cách làm: rà manifest/Context namespace, WorkManager manual init, AccountRestartActivity/NoDisplay, Firebase/Credential Manager/Billing API; khi được yêu cầu thì regenerate UniFFI/native libs, compile, chạy Kotlin/Robolectric/Compose tests hiện có và 5 routing tests. Giữ app ID/key debug hiện tại khi cài đè nếu không có chỉ dẫn khác.
- Xong khi: build/test phù hợp pass; mở diary legacy không mất dữ liệu; đổi locale không mất scope; Sign out/switch không mở nhầm DB/media; process restart không lặp hoặc làm sống lại worker của user cũ.
- Bằng chứng: source SHA, lệnh/kết quả, ABI/SDK, báo cáo test và ca nâng cấp từ APK cũ. APK chỉ tạo theo yêu cầu, trả đúng `android/app/build/outputs/apk/debug/app-debug.apk`.
- Chưa đủ: parse Kotlin hoặc unit Rust pass không thay compile/SDK test.

### T02 — Chốt ranh giới core và hợp đồng đa nền tảng

**P0 · TODO · có thể tự làm ngay.**

- Cách làm: kiểm kê từng model/API/storage field hiện có; ghi contract Android/iOS/wearable và backend. Tách business model dùng chung khỏi UI/Context/SDK; quy định đơn vị, null/unknown, lỗi, giới hạn payload và chủ sở hữu dữ liệu. Chốt phiên bản protocol/schema và cách nâng cấp.
- Xong khi: có bảng mapping field/API và quyết định rõ cho từng nơi đang đặc thù Android; có danh sách migration cần thiết; hợp đồng không phụ thuộc đường dẫn, Firebase SDK object hoặc đồng hồ của riêng một thiết bị. Chốt phạm vi sync text/GPS/metadata trước, media ở T08.
- Bằng chứng: tài liệu contract trong repo + test vectors; mọi quyết định còn mở được ghi ở mục 7, không tự gọi là đã được user duyệt.

### T03 — Canonical identity và migration dữ liệu cũ

**P0 · TODO · phụ thuộc T02; apply lên app thật phụ thuộc T01.**

- Cách làm: định nghĩa account ID ổn định của Kinetra, mapping identity provider và store customer; device ID/installation ID/source ID có vòng đời rõ. Map namespace Android và `local-owner` cũ sang canonical owner, giữ session/media IDs. Không đổi dữ liệu chỉ vì user đổi phương thức login.
- Xong khi: migration idempotent, không mất hoặc nhân đôi buổi/ảnh; ngắt migration rồi chạy lại được; A không đọc/ghi được B qua FFI, file, URI, cache, widget hoặc worker. Guest adoption là lựa chọn rõ, không âm thầm gộp account.
- Test: legacy có/không dữ liệu, nhiều account trên một máy, reinstall, liên kết provider, lỗi I/O giữa chừng và rollback/khôi phục được định nghĩa. Nếu gộp hai account đã tồn tại chưa có cơ chế xác minh cả hai thì phải từ chối rõ, không tự merge.

### T04 — Wire models và versioning trong Rust

**P0 · TODO · phụ thuộc T02/T03.**

- Cách làm: model versioned envelope cho operation/record: account, entity, operation ID, actor device, base/entity revision, source sequence và thời gian UTC; monotonic time/boot chỉ có nghĩa trong nguồn tương ứng. Quy định create/update/delete, ordering, idempotency và lỗi unsupported version.
- Xong khi: serialization test vectors dùng được cho Kotlin/Swift/backend; duplicate/unknown/missing field và phiên bản cũ/mới có hành vi xác định. Không nhận thành công rồi âm thầm bỏ trường/dữ liệu tương lai. Mét, m/s, ms, WGS84, timezone và giá trị chưa xác định nhất quán.
- Test: round-trip, dữ liệu hỏng/quá lớn, đổi timezone/DST, restart/boot khác, compatibility tối thiểu phiên bản hiện tại + phiên bản trước nếu được hỗ trợ.

### T05 — Đồng nhất nghiệp vụ Rust và FFI

**P1 · IN_PROGRESS · phần analytics đã có; phần tiếp theo phụ thuộc T02.**

- Cách làm: rà History/editor/Recap chọn khoảng ngày, offline visit/offer ledger và quyền còn trùng ở Kotlin. Chuyển phần nghiệp vụ có ích sang Rust, giữ renderer/formatting/geocoder/SDK ở adapter. Không gọi FFI cho từng pixel/UI frame hoặc đưa byte ảnh/video qua FFI.
- Xong khi: mỗi quy tắc có một nguồn quyết định, Kotlin/Swift chỉ chuyển input và hiển thị output; test hồi quy chứng minh cùng kết quả/định nghĩa trước đó. Mọi đổi định nghĩa phải ghi riêng và có đồng ý sản phẩm.
- Bằng chứng: API mới, mapping caller, fixtures và tests; benchmark khi tuyên bố tăng tốc. Core Rust host pass chưa chứng minh hiệu năng UI.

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
- Xong khi: retry không tạo thêm ảnh; không hiện file dở; thiếu dung lượng hoặc từ chối upload vẫn giữ original và tracking. Account switch/xóa không lộ URI hoặc tiếp tục upload nhầm owner.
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

### T12 — Account, migration, Family và xóa end-to-end

**P0 · CODE_READY · phụ thuộc T01/T03/T10; phân tán phụ thuộc T09.**

- Cách làm: chạy 5 routing tests, SDK linking/collision/reauth, legacy/guest adoption/separate account, switch khi background/rotate, export/notification/widget cleanup. Nghiệm thu Family 4 người, lời mời hết hạn/dùng lại/ghế cuối/rời/giải thể; xóa có recent auth, cancel renewal, fences/retry và cleanup.
- Xong khi: không lộ dữ liệu giữa account; owner không xem dữ liệu member; account xóa không còn truy cập hoặc tự được tạo lại bởi request cũ. **Phải giải quyết ca response xóa bị mất hoặc auth bị xóa trước khi client nhận xác nhận**, không chỉ case server trả success; dọn local đáng tin cậy mà không xóa namespace người khác.
- Test: process kill tại từng bước, lỗi I/O/network, dữ liệu cũ, pending payment, owner xóa group, thiết bị thành viên offline. Chốt/duyệt chính sách khôi phục Lifetime sau xóa; source hiện tại mất liên kết mua và chưa phải quyết định sản phẩm đã duyệt.

### T13 — Hồi quy UI và toàn bộ luồng Android

**P0 · CODE_READY · phần chạy cần user yêu cầu build và thiết bị/emulator.**

- Cách làm: checklist so HTML ở 360/412 dp, sáng/tối, VI/EN, font lớn, TalkBack và vùng chạm. Kiểm tra photo sheet không cắt đáy, avatar preview/edit, đổi locale, Start/ripple, GPS preview/location prompt, ⓘ/theme/marker môn.
- Xong khi: Camera/Calendar/album/Story ảnh-video/Share/Recap/widget và notification actions hoạt động đúng quyền; preview = file xuất; cancellation không ghi kết quả cũ vào view mới; gallery không bị dùng làm ảnh camera buổi tập ngoài quy tắc plan.
- Bằng chứng: test tự động phù hợp + ảnh/video device ghi build/SHA; codec/orientation/sharesheet/camera thật chưa test thì không đánh DONE. Không dùng bản mẫu mock làm bằng chứng production.

### T14 — GPS/khôi phục và điều khiển buổi tập

**P0 · IN_PROGRESS · Rust tests pass; cần trace/thiết bị và T01.**

- Cách làm: replay cùng fixture và trace thực ba môn, đứng yên, cua, hầm, GPS yếu/mất rồi về, không mạng, pause/resume thủ công, tắt màn hình, kill process/reboot và stale notification command. Giữ monotonic time theo device/boot, không cộng thời gian/quãng đường không quan sát được khi recovery.
- Xong khi: không tự Pause, không ghost route đứng yên, không nhân phiên/split/lệnh; lưu/mở lại được buổi dài khi offline/tắt màn hình. Sai số ngoài trời thoáng mục tiêu <2% trên tuyến có tham chiếu được ghi lại; vượt thì điều tra, không tự nới ngưỡng.
- Bằng chứng: trace được user đồng ý dùng và đã xử lý riêng tư, model máy/OS/build/môi trường; chỉ synthetic fixtures thì chưa DONE.

### T15 — Offline map và dữ liệu vùng

**P0 cho offline V1 · CODE_READY cho vùng nhỏ; gói tỉnh/thành TODO.**

- Cách làm: test consent/lần hai theo vùng, không tải khi từ chối, resume sau mạng/dung lượng/reboot, light/dark đủ asset khi airplane mode, quota cả hai style và account switch. Tách GPS khỏi tiến độ map. Rà native FileSource/cache theo namespace thực.
- Xong khi: vùng nhỏ đã tải render hoàn toàn offline, không tải trùng/âm thầm tiếp tục khi chưa đồng ý, không vượt giới hạn đã chốt/nguồn cho phép. Mất mạng chỉ có thể làm nền map thiếu, tuyến GPS vẫn lưu.
- Nếu triển khai gói tỉnh/thành: pipeline riêng, manifest region/version/bounds/size/hash, staging → verify → replace, nguồn/phân phối hợp lệ, CDN/quota được chủ app chấp thuận. Không gọi bounded region hiện tại là đã tải trọn tỉnh.

### T16 — Wearable vertical slice và quyền sở hữu phiên

**P1 · TODO · phụ thuộc T02–T07; lựa chọn thiết bị thực cần user.**

- Cách làm: dựng adapter mô phỏng trước rồi Wear OS/hardware đã chọn. Cùng core/contract cho Start/Pause/Resume/Finish, snapshot và lưu/truyền buổi offline. Chọn nguồn ghi chính rõ; phương án ban đầu là một owner cho một recording, không tự handoff giữa buổi. Handoff nếu cần phải có protocol và test riêng.
- Xong khi: start từ một phía không tạo hai buổi; remote command có operation/session/device/expected-state, retry không lặp tác dụng; lệnh cũ không tác động phiên mới. Nguồn GPS hai thiết bị không bị trộn thành tuyến giả.
- **Disconnect/lease timeout không tự Pause tracking.** Chỉ chặn/làm rõ quyền ghi hoặc lệnh remote không an toàn, giữ dữ liệu local để sync sau. Đồng hồ độc lập giữ được buổi rồi đồng bộ lại nếu đó là phạm vi thiết bị đã chọn.
- Bằng chứng: ít nhất một phone–watch client thật, trace disconnect/reconnect/offline, clock/boot khác. Fake watch chỉ nghiệm thu contract, không nghiệm thu Wear OS/Apple Watch.

### T17 — iOS/Swift adapter và tương thích Rust

**P1 · TODO · phụ thuộc T02–T07; build/device cần macOS/Xcode/SDK phù hợp.**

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

**P0 cho phát hành · BLOCKED bởi các cổng bắt buộc chưa hoàn tất.**

- Cách làm: tổng hợp phiên bản schema/FFI/protocol/min-supported-client, app version/signing, checklist permissions/store/brand/license/privacy, internal/closed beta và xử lý lỗi. Bám quy tắc store tại thời điểm gửi.
- Xong khi: T01–T19 và T21 đều DONE theo phạm vi hiện tại, D01–D08 đã chốt và các cổng R1–R5 đạt; không còn lỗi mất dữ liệu/lộ account/P0/P1. Có release candidate/bằng chứng và chủ app duyệt release rõ ràng để hoàn tất R6. Nếu user đổi sang đợt Android V1 riêng, ghi lại danh sách task được chuyển kỳ và checklist đã duyệt trước khi nghiệm thu; không tự bỏ task iOS/wear/sync.
- Artifact/build/publish: chỉ theo yêu cầu user. Ghi hash, app ID, version, signing fingerprint, commit, môi trường và báo cáo. Không tự upload hoặc thu phí thật.

### T21 — README giới thiệu sản phẩm và tài liệu phát triển

**P1 · DONE · yêu cầu bổ sung của user ngày 29/12/2026; chỉ thay tài liệu.**

- Cách làm: viết README tập trung giới thiệu Kinetra, trải nghiệm/tính năng và ảnh minh họa có ghi rõ dữ liệu mẫu; chuyển hướng dẫn kỹ thuật sang `docs/DEVELOPMENT.md`, lưu nội dung README cũ ở `docs/archive/README_DEVELOPMENT_2026-12-29.md` và sửa đường dẫn tương đối.
- Xong khi: trang chính không còn log build/test hoặc ghi chú review; phân biệt Android đang phát triển với roadmap iOS/wearable/sync; tài liệu kỹ thuật và nội dung cũ vẫn tìm được, các liên kết/ảnh nội bộ tồn tại. Không thay source, tài nguyên gốc hoặc chạy build.
- Bằng chứng: kiểm tra Markdown/local paths và `git diff --check`; không chạy test app vì chỉ sửa tài liệu. README và tài liệu đã có trên main ở commit `5d67d3d`. Task kế tiếp về kỹ thuật vẫn là T02/rá soát T01.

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
| D01 | Wearable đầu tiên: Wear OS hay hãng khác; standalone hay remote điều khiển | Làm contract/adapter giả, không chọn API hãng và không hứa hỗ trợ mọi thiết bị. |
| D02 | Cloud sync chỉ workout/metadata hay cả media, quota/Wi-Fi/retention/chi phí | Thiết kế metadata và blob contract; không upload tự động/bật dịch vụ tính phí. |
| D03 | Canonical identity, conflict/handoff và minimum client version | T02 đề xuất có test vectors; ghi quyết định trước T03/T04 migration. Không tự merge account hoặc GPS stream. |
| D04 | Firebase/Meta/Play account, app ID/key/SKU/deploy quyền | Giữ T10 BLOCKED; tiếp tục core và emulator. Không đổi production ID/key/SKU đã phát hành khi không được yêu cầu. |
| D05 | macOS/Xcode, iPhone/watch và Android tham chiếu | Làm source/host conformance trước; ghi test thực chưa chạy. |
| D06 | Operator/contact/market/age, Lifetime sau xóa, retention và pháp lý | Giữ draft, không publish placeholder hoặc coi đây là ý kiến pháp lý đã duyệt. |
| D07 | Phạm vi và thứ tự phát hành | Yêu cầu 30/12 là hoàn tất checklist trước release. Giữ tất cả task là bắt buộc cho hoàn tất file; chỉ tách Android V1 sớm khi user duyệt phạm vi mới rõ ràng. |
| D08 | Apple Developer/App Store Connect, signing/StoreKit sandbox và quyền phát hành iOS | Chuẩn bị adapter/test contract cục bộ; không tạo account trả phí/ký/phát hành khi chưa có cấu hình và quyền chủ app. |

Chỉ hỏi user thông tin thực sự chặn bước kế tiếp; không yêu cầu cung cấp mật khẩu, OTP hay thông tin thẻ. Quyết định kỹ thuật thuận nghịch trong phạm vi task có thể tự làm và ghi lại.

## 8. Nhật ký kế hoạch

| Ngày | Task / thay đổi | Bằng chứng / bước tiếp |
|---|---|---|
| 29/12/2026 | Lập v1 sau review kiến trúc, baseline `d1bce68`. Ghi rõ core reuse khác data sync; ưu tiên hợp đồng và identity trước cloud/wear/iOS. | Chỉ thay tài liệu/chỉ dẫn, không build/deploy. Lượt tiếp theo: T02 và phần rà source T01; các build/service vẫn chờ điều kiện nêu trên. |
| 29/12/2026 | T21 DONE: README thành trang giới thiệu sản phẩm; tài liệu kỹ thuật chuyển sang DEVELOPMENT, có bản lưu lịch sử. Đây là đổi phạm vi theo yêu cầu user, không thay thứ tự core/sync. | Kiểm tra link/ảnh nội bộ và diff; không build/deploy. Chưa commit/push. Tiếp theo T02 và phần rà T01. |
| 30/12/2026 | T20 vẫn BLOCKED: bổ sung bảng đã làm/chưa làm cho T01–T21, thống kê trạng thái và cổng R1–R6. D07 ghi rõ không tự bỏ task khỏi điều kiện hoàn tất; thêm D08 cho phát hành iOS. T21 xác nhận đã ở main qua `5d67d3d`. | Chỉ thay tài liệu/chỉ dẫn; kiểm tra task IDs/status/count/checklist/links và diff. Không build/deploy. User đã yêu cầu push main. Tiếp theo T02 và phần rà T01. |
