# Spec: Fish Caring, nhắc lịch chăm sóc bể cá

## 1. Mục tiêu

Người chơi thủy sinh thường có nhiều bể, mỗi bể nuôi loài khác nhau và có chế độ chăm khác nhau (cho ăn, thay nước, bón phân...). Rất khó nhớ hôm nay bể nào cần làm gì. Web app này cho người dùng khai báo bể, đặt lịch chăm cho từng bể (hoặc lịch chung không gắn bể nào, ví dụ thay nước cho trùn chỉ), nhắc đúng giờ trên điện thoại, và ghi nhận đã làm hay hoãn sang ngày mai.

Thước đo thành công của MVP:
- Đăng ký, tạo bể đầu tiên và đặt được một lịch chăm trong dưới 2 phút
- Đến giờ, điện thoại nhận được thông báo (Android: cả khi đóng trình duyệt; iPhone: sau khi thêm vào Màn hình chính)
- Mở trang "Hôm nay" là biết ngay việc nào cần làm, bấm một lần để hoàn thành hoặc hoãn
- Bấm "Tạm hoãn" thì ngày mai nhận lại thông báo đúng giờ cũ

## 2. Đối tượng

Người nuôi cá, chơi thủy sinh tại nhà, dùng điện thoại là chính. Tối ưu cho mobile (khoảng 390px); desktop chỉ cần không vỡ giao diện. Mỗi người dùng chỉ thấy dữ liệu của mình.

## 3. Phạm vi

**Trong MVP:** đăng ký/đăng nhập, quản lý bể, quản lý lịch chăm của từng bể, trang "Hôm nay", hoàn thành/tạm hoãn việc, lịch sử chăm bể, thông báo trong app, thông báo đẩy (Web Push) qua PWA.

**Ngoài MVP (làm sau, khi thật sự cần):** xác thực email, đăng nhập Google, ảnh bể, ghi thông số nước (pH, NH3, nhiệt độ), chia sẻ bể giữa nhiều người, email/Zalo/Telegram, app native (Capacitor), đa ngôn ngữ, thống kê/biểu đồ, thư viện loài cá, hoãn với thời gian tuỳ chọn, nhắc nhắc lại nhiều lần trong ngày.

## 4. Nghiệp vụ cốt lõi

- Một **người dùng** (User) có nhiều **bể** (Tank).
- Một bể có danh sách **cá** (TankFish: tên loài + số lượng, nhập tay) và nhiều **lịch chăm** (CareTask).
- Một lịch chăm có: loại việc, tiêu đề, ghi chú, giờ nhắc, kiểu lặp, và `nextDueAt` (thời điểm đến hạn kế tiếp, giờ Việt Nam).
- **Trước 30 phút** khi gần tới giờ hẹn (`nextDueAt <= now + 30 phút`) và lịch đang bật, hệ thống tạo đúng **một thông báo** cho lần hẹn đó, gửi push (nếu người dùng đã bật), và hiện lịch trong trang "Hôm nay" ở nhóm "Đến giờ / Quá hạn".
- Người dùng có hai hành động trên một việc đã đến hạn:
  - **Hoàn thành**: ghi một bản ghi `CareLog` (kết quả `DONE`) và tính `nextDueAt` kế tiếp.
  - **Tạm hoãn**: ghi `CareLog` (kết quả `SNOOZED`), lùi `nextDueAt` đúng 1 ngày (giữ nguyên giờ). Đến thời điểm mới, hệ thống thông báo lại.

### 4.1 Loại việc và kiểu lặp

Loại việc (`type`): `FEED` (cho ăn), `WATER_CHANGE` (thay nước), `FERTILIZE` (bón phân), `OTHER` (việc khác, dùng tiêu đề tự đặt). Mỗi loại có thêm **một ô nhập riêng, không bắt buộc**:
- `FEED`: `foodName` (loại thức ăn, chữ, tối đa 100 ký tự), ví dụ "Hạt 1mm"
- `WATER_CHANGE`: `waterChangePercent` (thay bao nhiêu % nước bể, số nguyên 1 đến 100)
- `FERTILIZE`: `fertilizerMl` (bao nhiêu ml phân nước, từ 0,1 đến 1.000, tối đa 1 chữ số thập phân)
- `OTHER`: không có ô riêng

Server chỉ lưu ô riêng khớp với `type`; ô của loại khác bị bỏ qua (lưu `null`), nên đổi loại việc thì giá trị ô của loại cũ bị xoá.

Kiểu lặp (`repeatType`):
- `DAILY`: mỗi ngày vào `timeOfDay` (HH:mm); không dùng `intervalDays` và `startDate` (lưu `null`)
- `EVERY_N_DAYS`: mỗi `intervalDays` ngày (2 đến 60) vào `timeOfDay`. `startDate` bắt buộc, có thể ở quá khứ
- `ONCE`: một lần vào `startDate` lúc `timeOfDay`, **phải ở tương lai** khi tạo hoặc khi đổi ngày giờ (quá khứ trả `400` ở khoá `startDate`); sau khi hoàn thành thì tự tắt

Ví dụ: "Cho ăn 8:00 mỗi ngày", "Thay 30% nước 19:00 mỗi 7 ngày", "Bón phân nền 20:00 mỗi 3 ngày", "Bón thử thuốc 25/11 21:00 một lần".

### 4.2 Quy tắc tính lịch (hàm thuần, có unit test)

Toàn hệ thống dùng một múi giờ duy nhất là giờ Việt Nam (`Asia/Ho_Chi_Minh`, UTC+7, không có giờ mùa hè). Mọi thời điểm lưu và tính bằng `LocalDateTime` theo giờ này, không có múi giờ riêng theo người dùng.

- Tạo lịch (hàm `firstDue`; so sánh với `now` là nghiêm ngặt, đúng bằng `now` tính là đã qua):
  - `DAILY`: hôm nay lúc `timeOfDay` nếu còn sau `now`, không thì ngày mai
  - `EVERY_N_DAYS`: các mốc là `startDate + k x intervalDays` (k = 0, 1, 2...) lúc `timeOfDay`; lấy mốc đầu tiên sau `now`
  - `ONCE`: đúng `startDate` lúc `timeOfDay`
- **Hoàn thành**: lấy `base = max(now, nextDueAt)` rồi lấy ngày của `base` (giờ Việt Nam). `DAILY`: ngày kế tiếp = ngày đó + 1. `EVERY_N_DAYS`: ngày đó + `intervalDays`. Ghép với `timeOfDay`. `ONCE`: tắt lịch (`enabled = false`). Nghĩa là hoàn thành trễ không làm dồn lịch, hoàn thành sớm không bị nhắc lại trong cùng ngày.
- **Tạm hoãn**: `nextDueAt = nextDueAt + 1 ngày` (cộng đúng 1 ngày lịch, giữ nguyên giờ). Nếu việc đã quá hạn nhiều ngày, hoãn vẫn chỉ cộng 1 ngày từ `nextDueAt` hiện tại; nếu kết quả vẫn ở quá khứ thì dùng cùng giờ của ngày mai tính từ `now`.
- Hoàn thành hoặc tạm hoãn **chỉ áp dụng cho lịch đang bật**: lịch đang tắt trả `409 CONFLICT` (không ghi nhật ký). Hoàn thành hoặc hoãn **sớm** (việc chưa đến giờ) cũng được, cả ở API lẫn giao diện (trang Hôm nay có hai nút cho cả nhóm "Sắp tới hôm nay"). Vì `base = max(now, nextDueAt)` nên hoàn thành sớm tính từ ngày hẹn chứ không từ ngày bấm: lịch hằng ngày hẹn 21:00 tối nay, bấm lúc 10:00 thì lần sau là 21:00 ngày mai; lịch "Mỗi 7 ngày" hẹn ngày 24/11, hoàn thành ngày 21/11 thì lần sau là 1/12 (giữ nhịp). Hoãn việc chưa đến giờ cộng đúng 1 ngày vào `nextDueAt` (21:00 tối nay thành 21:00 ngày mai). Hoãn một lịch `ONCE` vẫn giữ lịch bật.
- Tạm hoãn không đổi lịch lặp: lần đến hạn sau của lịch được tính lại từ lúc hoàn thành như trên.
- Sửa `timeOfDay`, kiểu lặp, số ngày hoặc ngày bắt đầu thì tính lại `nextDueAt` như khi tạo mới. Sửa tiêu đề, ghi chú, loại việc hay các ô riêng **không** tính lại (không làm mất lần đã hoãn).
- Tắt lịch (`enabled = false`): `nextDueAt = null`, không tạo thông báo; bật lại thì tính lại `nextDueAt` như khi tạo mới. Bật lại lịch `ONCE` đã qua thời điểm trả `400` ở khoá `startDate` (người dùng cần sửa ngày giờ).

### 4.3 Quy tắc biên

- Thông báo được tạo **trước 30 phút** so với giờ hẹn (hằng số, chưa cấu hình được). `due_at` của thông báo là giờ hẹn thật. Nội dung lưu sẵn: "Bể Mini 30L: sắp đến giờ cho ăn (08:00)" khi giờ hẹn còn ở tương lai, "Bể Mini 30L: đến giờ cho ăn" khi đã đến hoặc quá giờ hẹn; lịch không gắn bể ghi "Việc chung" thay cho tên bể.
- Mỗi (`taskId`, `dueAt`) chỉ có một thông báo (không tạo trùng khi scheduler chạy lại).
- Việc quá hạn nhiều ngày không sinh nhiều thông báo; mỗi lịch chỉ có tối đa một thông báo chưa xử lý.
- Hoàn thành hoặc hoãn một việc thì thông báo tương ứng chuyển sang trạng thái đã xử lý (`resolved`). Tắt lịch, bật lại lịch và sửa thời gian của lịch (giờ, kiểu lặp, số ngày, ngày bắt đầu) cũng làm thông báo chưa xử lý của lịch đó thành đã xử lý, để thông báo cũ không chặn thông báo cho lần hẹn mới. Sửa tiêu đề hay ghi chú thì không.
- Xoá bể thì xoá luôn cá, lịch gắn bể đó, thông báo và nhật ký chăm của bể đó. **Lịch không gắn bể ("Việc chung") không bị ảnh hưởng.** Xoá bể cần hộp thoại xác nhận.
- **Lịch chăm có thể không gắn bể nào** ("Việc chung", ví dụ thay nước cho trùn chỉ): `tankId` là `null`. Lịch luôn thuộc về một người dùng (`user_id`). Sửa lịch được đổi bể gắn kèm (từ bể này sang bể khác, từ bể sang không gắn bể và ngược lại); đổi bể **không** tính lại `nextDueAt`. `tankId` trỏ tới bể của người khác trả `404`.
- Xoá lịch cần xác nhận; nhật ký đã ghi của lịch đó vẫn giữ theo bể, hiển thị theo tiêu đề đã lưu lúc ghi.
- **Nhật ký là ảnh chụp lúc ghi**: lưu tiêu đề và bể (hoặc không có bể) tại thời điểm hoàn thành/hoãn; sau đó đổi tên hay đổi bể của lịch không sửa nhật ký cũ. Mỗi nhật ký có chủ riêng (`user_id`). Danh sách nhật ký mặc định 50 mục, mới nhất trước; `limit` được giữ trong khoảng 1 đến 100.
- Tên bể không rỗng, tối đa 100 ký tự (được cắt khoảng trắng hai đầu). **Cho phép trùng tên**, kể cả trong cùng một người dùng; không có giới hạn số bể.
- **Kích thước bể là không bắt buộc** và nhập theo một trong hai cách: (a) nhập **dài, rộng, cao** (cm) để hệ thống tính thể tích, hoặc (b) nhập thẳng **thể tích** (lít). Nhập kích thước thì phải nhập **đủ cả ba cạnh** hoặc không nhập cạnh nào. Mỗi cạnh từ 0,1 đến 1.000 cm; thể tích từ 0,1 đến 10.000 lít; cả hai tối đa 1 chữ số thập phân.
- Khi có dài, rộng, cao thì **server tính thể tích** = dài x rộng x cao / 1000, làm tròn nửa lên 1 chữ số thập phân (60 x 30 x 36 cm = 64,8 lít) và bỏ qua thể tích client gửi; thể tích tính ra vượt 10.000 lít hoặc dưới 0,1 lít bị từ chối. Frontend dùng cùng công thức để hiện thể tích ngay khi gõ. Kích thước đã nhập được lưu để sửa lại; sửa bể mà không gửi kích thước thì kích thước bị xoá.
- Bể không có thông tin "loại bể". Ghi chú tối đa 1.000 ký tự. Ngày setup có thể để trống.
- Cá trong bể: tối đa 50 dòng mỗi bể; mỗi dòng có tên loài (1 đến 100 ký tự), số lượng (số nguyên từ 1 đến 9.999) và trạng thái `ALIVE` (còn sống) hoặc `DEAD` (đã chết). Danh sách cá hiển thị **cá mới lên trước**; danh sách bể hiển thị **bể mới tạo lên trước**.
- Sửa bể gửi lại toàn bộ danh sách cá và thay thế danh sách cũ (đúng thứ tự đang hiển thị).
- Không giới hạn số lịch chăm mỗi bể. Lịch có tiêu đề 1 đến 100 ký tự, ghi chú tối đa 500 ký tự. Trong chi tiết bể, lịch xếp: đang bật trước (lần đến hạn gần nhất trước), lịch tắt cuối.
- Người dùng không bao giờ truy cập được dữ liệu của người khác; truy cập sai id trả 404.

## 5. Màn hình (mobile-first)

### 5.0 Routes (FE)

`/login`, `/register`, `/forgot-password` (nhập email để nhận liên kết đặt lại mật khẩu), `/reset-password?token=...` (đặt mật khẩu mới), `/` (Hôm nay), `/tanks` (danh sách bể), `/tanks/new`, `/tanks/:id` (chi tiết bể), `/tanks/:id/edit`, `/tanks/:id/tasks/new` (thêm lịch vào bể), `/tasks/new` (thêm lịch không gắn bể), `/tasks/:taskId/edit` (sửa lịch, kể cả đổi bể), `/tasks/:taskId/copy` (sao chép lịch sang bể khác: mở form điền sẵn, chỉ tạo lịch mới khi bấm "Lưu bản sao"), `/notifications`, `/settings`. Bốn route đầu (`/login`, `/register`, `/forgot-password`, `/reset-password`) không cần đăng nhập, các route còn lại cần. Có trang 404 tiếng Việt.

Điều hướng dưới đáy màn hình (mobile): Hôm nay, Bể của tôi, Thông báo (có chấm số chưa đọc), Cài đặt.

### 5.1 Đăng ký / Đăng nhập
- Đăng ký: tên hiển thị, email, mật khẩu (tối thiểu 8 ký tự) và ô **Nhập lại mật khẩu** (phải khớp, kiểm tra ở FE; API không nhận trường này). Thành công thì đăng nhập luôn
- Đăng nhập: email + mật khẩu; báo lỗi chung "Email hoặc mật khẩu không đúng" (không tiết lộ email có tồn tại). API trả `401` với `code = INVALID_CREDENTIALS` cho cả email lạ lẫn sai mật khẩu
- Email được chuẩn hoá (cắt khoảng trắng, chữ thường); mật khẩu 8 đến 72 ký tự; tên hiển thị 1 đến 100 ký tự
- Quên mật khẩu: link "Quên mật khẩu?" ở màn đăng nhập mở `/forgot-password`. Người dùng nhập email, màn hình luôn báo "Nếu email này đã đăng ký, bạn sẽ nhận được email…" dù email có tài khoản hay không. Email chứa liên kết `<APP_URL>/reset-password?token=...`; mở liên kết thì nhập mật khẩu mới (8 đến 72 ký tự) và nhập lại, xong chuyển về màn đăng nhập kèm thông báo. Liên kết dùng được một lần và hết hạn sau 30 phút (hằng số); xin liên kết mới thì liên kết cũ mất hiệu lực; đổi mật khẩu xong mọi liên kết còn lại của tài khoản đó bị huỷ. Liên kết hỏng, đã dùng hoặc hết hạn: báo lỗi kèm nút "Yêu cầu liên kết mới". Đổi mật khẩu **không** đăng xuất các thiết bị đang đăng nhập (JWT không có trạng thái phía server; token tự hết hạn)
- Thông điệp API bằng tiếng Anh kèm `code`; FE hiển thị tiếng Việt theo `code`
- Đăng xuất ở trang Cài đặt

### 5.2 Hôm nay `/`
- Nhóm "Đến giờ / Quá hạn": lịch bật có `nextDueAt <= now` (cũ nhất trước); mỗi việc một thẻ gồm tên bể (hoặc **"Việc chung"** nếu không gắn bể), loại việc, tiêu đề, chi tiết theo loại, ghi chú, giờ hẹn, viền đỏ khi thuộc ngày trước hôm nay; hai nút lớn "Hoàn thành" và "Hoãn đến mai" (khoá trong lúc gửi, xong thì tải lại danh sách và báo bằng toast)
- Nhóm "Sắp tới hôm nay": lịch bật có `now < nextDueAt < 00:00 ngày mai` (giờ Việt Nam, sớm nhất trước); cũng có hai nút "Hoàn thành" và "Hoãn đến mai" (kiểu nút nhẹ, vì nút chính của màn hình là "Hoàn thành" của việc đã đến giờ)
- **Đếm lùi trên mỗi thẻ** (nhãn nổi ở góc phải, tính theo giờ Việt Nam, tự cập nhật mỗi 15 giây và khi mở lại app): chưa đến giờ thì "Còn 25 phút" / "Còn 2 giờ 15 phút" (làm tròn lên, nên không bao giờ hiện "Còn 0 phút"; còn từ 15 phút trở xuống thì nhãn đổi sang màu nhấn); trong phút đầu tiên sau giờ hẹn là "Đến giờ rồi"; quá giờ thì "Quá hạn 15 phút" / "Quá hạn 2 giờ 30 phút" / "Quá hạn 2 ngày". Màu đi kèm biểu tượng và chữ. Khi một việc ở "Sắp tới hôm nay" đến giờ, trang tự tải lại danh sách (tối đa một lần mỗi nhịp 15 giây) để việc đó chuyển sang nhóm "Đến giờ / Quá hạn"
- **Hiệu ứng khi hoàn thành**: bấm "Hoàn thành" thành công thì giữa màn hình hiện dấu tích xanh nảy lên kèm vòng sóng và tia sáng (khoảng 1 giây, không chặn thao tác, bản thân nó không đọc cho trình đọc màn hình vì toast đã báo bằng chữ) và phát tiếng "ting" hai nốt. Không có hiệu ứng khi hoãn hoặc khi lỗi. Tiếng được tạo bằng Web Audio (không có file âm thanh), mở khoá ngay trong lúc bấm vì trình duyệt chỉ cho phát âm sau một thao tác chạm. Thiết bị bật chế độ giảm chuyển động (`prefers-reduced-motion`) thì chỉ mờ dần thay vì nảy
- Trạng thái rỗng thân thiện ("Hôm nay không có việc gì, nghỉ ngơi thôi")
- Banner mời bật thông báo nếu chưa bật (xem mục 7; làm ở M8)

### 5.3 Danh sách bể `/tanks` và chi tiết bể `/tanks/:id`
- Danh sách: thẻ bể (tên, thể tích, số lịch, việc kế tiếp), nút nổi "Thêm bể". Bên dưới có mục **"Việc chung"**: danh sách lịch không gắn bể (cùng thẻ lịch với công tắc bật/tắt, sửa, xoá như ở chi tiết bể), nút phụ "Thêm lịch chung" và trạng thái rỗng "Chưa có việc chung. Ví dụ: thay nước cho trùn chỉ."
- Form bể: tên; kích thước (không bắt buộc) chọn bằng nút phân đoạn "Nhập thể tích" (một ô lít) hoặc "Nhập kích thước" (ba ô dài, rộng, cao tính bằng cm, hiện thể tích ngay khi gõ); ngày setup; ghi chú; danh sách cá (tên loài + số lượng + trạng thái còn sống/đã chết, thêm/xoá nhanh; đàn cá chết một phần thì tách thành hai dòng)
- Chi tiết bể: thông tin bể, danh sách lịch chăm (bật/tắt nhanh, sửa, xoá, hiển thị "Mỗi ngày 08:00" / "Mỗi 7 ngày 19:00" / "Một lần 25/11 21:00" và lần đến hạn kế tiếp), nút "Thêm lịch chăm", lịch sử chăm gần đây (50 mục, mới nhất trước)

### 5.4 Form lịch chăm
- **Gắn với** (ô chọn): "Không gắn bể" hoặc một trong các bể của người dùng; mở form từ chi tiết bể thì chọn sẵn bể đó, mở từ "Việc chung" thì chọn sẵn "Không gắn bể"
- Loại việc (nút phân đoạn: Cho ăn / Thay nước / Bón phân / Khác), tiêu đề (tự điền theo loại nếu người dùng chưa tự sửa; "Khác" để trống), **ô riêng theo loại** (không bắt buộc: "Loại thức ăn", "Thay bao nhiêu % nước", "Lượng phân nước (ml)"), ghi chú, kiểu lặp (nút phân đoạn), giờ nhắc (**bấm ô để mở khung chọn từ dưới lên với hai cột cuộn: giờ 00 đến 23 và phút bước 5**, luôn 24 giờ, nút "Xong" để áp dụng, "Huỷ" để giữ giờ cũ; không dùng ô giờ của trình duyệt nên không có AM/PM; lịch cũ có phút lẻ như 19:07 vẫn hiện đủ và được giữ khi mở khung), số ngày (khi `EVERY_N_DAYS`), ngày bắt đầu (khi `EVERY_N_DAYS`) hoặc ngày (khi `ONCE`). **Ô ngày gõ theo `dd/MM/yyyy`** (tự thêm dấu `/` khi gõ) kèm nút biểu tượng lịch mở bộ chọn ngày của trình duyệt, không phụ thuộc ngôn ngữ trình duyệt; ngày không có thật (30/02) bị báo lỗi
- Xem trước dòng "Lần nhắc đầu tiên: ..." theo giờ Việt Nam (frontend dùng cùng công thức `firstDue`, lấy "bây giờ" theo giờ Việt Nam chứ không theo múi giờ điện thoại)
- **Sao chép lịch**: mỗi thẻ lịch có nút "Sao chép" (cả ở chi tiết bể lẫn "Việc chung"). Bấm vào mở form `/tasks/:taskId/copy` điền sẵn toàn bộ nội dung của lịch gốc, ô "Gắn với" chọn sẵn bể đầu tiên khác bể gốc (có thể đổi, kể cả "Không gắn bể"); chưa tạo gì cho đến khi bấm "Lưu bản sao" (`POST /api/tasks`, lịch gốc giữ nguyên). Lịch "Một lần" gốc đã quá hạn thì ngày điền sẵn là hôm nay; ngày trong quá khứ vẫn bị báo lỗi như khi thêm mới
- Thẻ lịch trong chi tiết bể hiện tiêu đề kèm chi tiết theo loại ("Thay 30% nước", "Bón 5,5 ml phân nước", "Thức ăn: Hạt 1mm")

### 5.5 Thông báo `/notifications`
- Danh sách thông báo mới nhất trước: nội dung ("Bể Mini 30L: đến giờ cho ăn"), thời gian, trạng thái chưa đọc/đã đọc/đã xử lý
- Bấm vào thông báo thì đánh dấu đã đọc (`POST /api/notifications/{id}/read`) và mở trang "Hôm nay" (việc nằm ở "Sắp tới hôm nay" cho đến khi đến giờ); có nút "Đánh dấu đã đọc tất cả" (chỉ hiện khi có thông báo chưa đọc). Trạng thái hiện bằng chữ kèm biểu tượng: Chưa đọc / Đã đọc / Đã xử lý
- Thanh điều hướng có chấm số thông báo chưa đọc trên chuông ("9+" khi nhiều hơn 9, kèm chữ cho trình đọc màn hình)
- FE gọi lại số chưa đọc mỗi 60 giây khi tab đang hiển thị (và ngay khi tab hiển thị lại; không gọi khi tab ẩn); trang thông báo cũng tải lại danh sách mỗi 60 giây. Sau khi hoàn thành/hoãn ở trang Hôm nay thì tải lại số chưa đọc ngay

### 5.6 Cài đặt `/settings`
- Tên hiển thị, bật/tắt thông báo đẩy trên thiết bị này, đăng xuất
- **Âm thanh**: công tắc "Âm thanh khi hoàn thành việc" (mặc định bật, nhớ trong `localStorage` của từng thiết bị); bật lại thì phát thử một tiếng
- **Góp ý cho nhà phát triển**: một ô nhập (tối đa 2.000 ký tự, có bộ đếm) và nút "Gửi góp ý"; gửi xong báo bằng toast, ô nhập được xoá, gửi lỗi thì giữ nguyên chữ đã gõ. Người dùng chỉ gửi: app không có danh sách, lịch sử hay số lượng góp ý đã gửi. Nhà phát triển đọc góp ý trực tiếp trong bảng `feedbacks` của database (ví dụ `SELECT created_at, user_id, message FROM feedbacks ORDER BY id DESC`). Tính năng này nằm ngoài danh sách MVP ban đầu, thêm theo yêu cầu riêng

### 5.8 Giữ đăng nhập
- FE kiểm tra thời hạn token (đọc `exp` trong JWT, không cần gọi server) khi mở app, khi app trở lại màn hình trước (app cài ra màn hình chính được mở lại chứ không tải lại trang) và mỗi giờ khi app đang mở. Còn dưới 1 ngày thì gọi `POST /api/auth/refresh`, lưu token mới
- Lỗi mạng khi gia hạn thì bỏ qua và thử lại lần kiểm tra sau; token đã hết hạn thì vẫn theo luồng 401, về `/login`
- Hệ quả: dùng app ít nhất một lần trong mỗi 29 ngày thì không phải đăng nhập lại. Quá 30 ngày không mở thì phải đăng nhập lại

### 5.7 Thành phần dùng chung
- Chế độ sáng/tối theo hệ thống
- Chữ lớn, vùng chạm tối thiểu 44px
- Mọi chuỗi giao diện bằng tiếng Việt; mọi danh sách có trạng thái rỗng, đang tải và lỗi
- Mọi ô ngày (ngày setup, ngày bắt đầu của lịch) gõ và hiển thị theo `dd/MM/yyyy`, mọi giờ (giờ nhắc) chọn bằng hai cột cuộn và hiển thị theo `HH:mm` 24 giờ (không AM/PM), không theo ngôn ngữ của trình duyệt
- Xoá bể / lịch cần hộp thoại xác nhận

## 6. Mô hình dữ liệu

Bảng MySQL, tạo bằng Flyway (`V1__init.sql`). Khoá chính `BIGINT AUTO_INCREMENT` (id số), thời gian kiểu `DATETIME(3)` lưu giờ Việt Nam (UTC+7). **Mọi bảng đều có hai cột `created_at` và `updated_at` (NOT NULL)**, do ứng dụng ghi (không dùng giá trị mặc định của DB); mô tả dưới đây không nhắc lại hai cột này.

```
users
  id, email (unique, lowercase), password_hash, display_name

tanks
  id, user_id (FK), name, volume_liters (DECIMAL(7,1), nullable),
  length_cm, width_cm, height_cm (DECIMAL(5,1), nullable; đủ cả ba hoặc không có),
  setup_date (nullable), note (nullable)
  index (user_id, name)   -- chỉ để tra cứu nhanh; cho phép trùng tên

tank_fish
  id, tank_id (FK), species_name, quantity (int >= 1),
  status (TINYINT: 1 = còn sống, 0 = đã chết)

care_tasks
  id, user_id (FK, cascade), tank_id (nullable FK, cascade; null = lịch không gắn bể), type ('FEED'|'WATER_CHANGE'|'FERTILIZE'|'OTHER'),
  title, note (nullable),
  repeat_type ('DAILY'|'EVERY_N_DAYS'|'ONCE'),
  interval_days (nullable), time_of_day (TIME), start_date (nullable, DATE),
  food_name (nullable, VARCHAR 100), water_change_percent (nullable, INT),
  fertilizer_ml (nullable, DECIMAL(6,1)),   // ba ô riêng theo loại việc (migration V3)
  enabled, next_due_at (nullable)
  index (enabled, next_due_at), index (user_id), index (tank_id)
  // migration V4: thêm user_id (điền từ bể cũ), cho phép tank_id null

care_logs
  id, user_id (FK, cascade; migration V5), tank_id (nullable FK, cascade; null cho lịch không gắn bể),
  task_id (nullable, SET NULL khi xoá lịch), task_title,
  result ('DONE'|'SNOOZED'), due_at, acted_at

notifications
  id, user_id (FK), task_id (FK, cascade), due_at, message,
  status ('UNREAD'|'READ'|'RESOLVED')
  unique (task_id, due_at)

push_subscriptions
  id, user_id (FK), endpoint (unique), p256dh, auth, user_agent

password_reset_tokens
  id, user_id (FK, cascade), token_hash (CHAR(64), unique: SHA-256 dạng hex của mã trong liên kết; không lưu mã gốc), expires_at
  index (user_id), index (expires_at)

feedbacks
  id, user_id (FK, nullable, SET NULL khi xoá tài khoản), message (tối đa 2000 ký tự), created_at, updated_at
  index (created_at)
```

Enum và hàm thuần ở BE: `RepeatType`, `TaskType`; lớp `ScheduleCalculator` với `firstDue(...)`, `nextAfterComplete(...)`, `snooze(...)` (có unit test, xem mục 10).

## 7. Thông báo đẩy (Web Push)

- Ứng dụng là PWA: `manifest` + service worker, cài được lên Màn hình chính
- Khoá VAPID đọc từ biến môi trường (`VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT`); FE lấy public key qua `GET /api/push/public-key`. Khoá dạng base64url chuẩn Web Push (public = điểm P-256 không nén 65 byte, private = 32 byte), `VAPID_SUBJECT` là `mailto:` hoặc `https://`. Tạo cặp khoá bằng `java -cp target/classes com.fishcaring.service.VapidKeyGenerator`. **Không cấu hình thì push tắt êm** (ứng dụng vẫn chạy, `public-key` trả `404 NOT_FOUND`, FE ẩn nút); chỉ cấu hình một phần hoặc khoá sai thì ứng dụng không khởi động. Đổi khoá thì các thiết bị đã đăng ký không nhận được nữa và cần bật lại
- Người dùng bấm "Bật thông báo" thì FE xin quyền, đăng ký `PushManager.subscribe`, gửi subscription lên `POST /api/push/subscribe`; tắt thì `DELETE /api/push/subscribe`. Một thiết bị (endpoint) chỉ thuộc một người dùng tại một thời điểm: đăng ký lại từ cùng thiết bị thì đổi khoá, và nếu người khác đăng nhập trên thiết bị đó thì thiết bị chuyển sang người đó. `DELETE` chỉ xoá thiết bị của chính mình (của người khác thì không làm gì, vẫn `204`)
- Scheduler của BE chạy mỗi phút (và một lần lúc khởi động; tắt bằng `app.scheduler.enabled=false`): tìm lịch `enabled` có `next_due_at <= now + 30 phút` chưa có thông báo chưa xử lý, tạo `notifications`, rồi gửi push tới mọi subscription của người dùng (chỉ cho thông báo **mới tạo**, nên không gửi trùng). Gửi bất đồng bộ (luồng ảo, timeout 10 giây) để không làm chậm scheduler; lỗi một thiết bị không ảnh hưởng thiết bị khác. Push lỗi `404/410` thì xoá subscription. Nội dung mã hoá theo RFC 8291 (`aes128gcm`) và ký VAPID theo RFC 8292 (ES256), cài bằng JDK + Nimbus (không thêm thư viện), kiểm bằng vector mẫu của RFC 8291. Payload JSON `{ title, body, url, tag }`: vì điện thoại đã hiện sẵn tên app nên `title` là nơi cần chăm (tên bể hoặc "Việc chung") và `body` là việc cần làm viết hoa chữ đầu (ví dụ "Sắp đến giờ cho ăn (08:15)"); ghép lại thành đúng nội dung thông báo trong app, `url` là `/`, `tag` là `task-<id>` (thông báo mới về cùng lịch thay thế thông báo cũ trên thiết bị); `TTL` 2 giờ, `Urgency: normal`
- Service worker `sw.js` nhận `push` và hiện thông báo (payload hỏng thì hiện "Có việc cần chăm."); bấm vào thì focus tab đang mở và chuyển tới `/` (Hôm nay), không có tab thì mở mới; chỉ mở đường dẫn trong app. **Không cache offline**: không có `fetch` handler, app luôn tải từ mạng. `manifest.webmanifest` (tên, `lang: vi`, `display: standalone`, icon 192/512 và bản maskable) và `apple-touch-icon` để cài lên Màn hình chính
- Hỗ trợ nền tảng:
  - Android (Chrome, Edge, Firefox): nhận push kể cả khi đóng trình duyệt, không bắt buộc cài PWA
  - iPhone/iPad (iOS/iPadOS 16.4 trở lên): chỉ nhận push khi web app đã được "Thêm vào Màn hình chính" (Safari -> Chia sẻ -> Thêm vào Màn hình chính); mở bằng tab Safari thường không bật được. Dưới 16.4 không hỗ trợ
  - Máy tính: các trình duyệt chính đều nhận
- FE phát hiện iOS chưa cài PWA thì hiện hướng dẫn tiếng Việt từng bước thay cho nút "Bật thông báo"; trình duyệt không hỗ trợ hoặc máy chủ chưa có khoá VAPID thì ẩn nút và chỉ dùng thông báo trong app; quyền bị chặn thì hướng dẫn mở cài đặt trình duyệt. Trạng thái bật/tắt lấy từ trình duyệt (`PushManager.getSubscription()`); mỗi lần mở Hôm nay hoặc Cài đặt, thiết bị đã bật được đăng ký lại với máy chủ (idempotent) để máy chủ theo kịp trình duyệt
- Banner mời bật ở trang Hôm nay (chỉ khi hỗ trợ, chưa bật, quyền chưa bị chặn); "Để sau" ẩn banner và nhớ trong `localStorage` của thiết bị
- Đăng xuất gọi `DELETE /api/push/subscribe` cho thiết bị này trước khi xoá token, để thông báo của người này không đổ về máy người khác dùng sau (lỗi mạng không chặn đăng xuất; đăng ký của trình duyệt được giữ, đăng nhập lại thì đăng ký lại)
- Yêu cầu HTTPS khi triển khai thật (localhost dùng được khi dev)

## 8. API (REST, JSON, prefix `/api`)

Xác thực: header `Authorization: Bearer <JWT>` (HS256, claim `sub` = id user). JWT hết hạn sau `JWT_EXPIRES_DAYS` ngày (mặc định 7; bản triển khai đặt 30). Không có refresh token riêng: FE đọc `exp` trong JWT và khi token còn dưới 1 ngày thì gọi `POST /api/auth/refresh` để lấy token mới (xem mục 5.8). Token đã hết hạn thì không gia hạn được, người dùng phải đăng nhập lại. `JWT_SECRET` bắt buộc, tối thiểu 32 ký tự, không có giá trị mặc định. Thiếu hoặc sai token trả `401` với `code = UNAUTHORIZED`. `register` trả `201`, `login` trả `200`. Lỗi trả về dạng `{ "code": "...", "message": "...", "fieldErrors": { ... } }`.

```
POST   /api/auth/register          { email, password, displayName } -> { token, user }
POST   /api/auth/login             { email, password } -> { token, user }
POST   /api/auth/forgot-password   { email } -> 204: luôn trả 204 (email lạ, email có tài khoản, gửi quá sớm hay chưa cấu hình email đều giống nhau) để không dò được email nào đã đăng ký. Chỉ khi email có tài khoản mới tạo mã và gửi email; hai yêu cầu của cùng một tài khoản cách nhau dưới 1 phút thì yêu cầu sau bị bỏ qua. Email gửi ngầm sau khi ghi DB xong, gửi lỗi chỉ được ghi log (không ghi liên kết)
POST   /api/auth/reset-password    { token, password } -> 204: đổi mật khẩu cho chủ của mã; mã sai/đã dùng/hết hạn: 400 với `code = INVALID_RESET_TOKEN`; mật khẩu không hợp lệ: 400 `VALIDATION_ERROR` (mã chưa bị tiêu)
POST   /api/auth/refresh           (cần token còn hạn) -> { token, user }: đổi token hiện tại lấy token mới cùng hạn `JWT_EXPIRES_DAYS`; token hết hạn hoặc sai: 401
GET    /api/me                     -> user
PATCH  /api/me                     { displayName? } -> user

GET    /api/tanks                  -> [{ id, name, volumeLiters, taskCount, nextDueAt }] (bể mới tạo trước)
POST   /api/tanks                  TankRequest -> 201 tank
GET    /api/tanks/{id}             -> tank (gồm `fish` và `tasks`)
PUT    /api/tanks/{id}             TankRequest -> tank (thay toàn bộ danh sách cá)
DELETE /api/tanks/{id}             -> 204 (xoá cả cá, lịch, nhật ký, thông báo của bể)
```

`TankRequest` / `tank`:

```
TankRequest { name, volumeLiters?, lengthCm?, widthCm?, heightCm?, setupDate?, note?, fish?: [FishRequest] }
FishRequest { speciesName, quantity, status }          // status: "ALIVE" | "DEAD"
tank        { id, name, volumeLiters, lengthCm, widthCm, heightCm, setupDate, note, createdAt, updatedAt,
              fish: [{ id, speciesName, quantity, status }] }   // cá mới lên trước
```

Kích thước: gửi đủ `lengthCm`, `widthCm`, `heightCm` (server tính `volumeLiters`, bỏ qua giá trị client gửi) hoặc chỉ gửi `volumeLiters`; gửi thiếu một hai cạnh trả `400` với khoá lỗi là tên các cạnh còn thiếu, thể tích tính ra ngoài khoảng 0,1 đến 10.000 lít trả `400` với khoá `volumeLiters`. Số thập phân JSON, ví dụ `64.8`. Trường `type` cũ (nếu client còn gửi) bị bỏ qua. Danh sách `fish` trong request là thứ tự hiển thị (cá mới lên trước). Lỗi validation của một dòng cá có khoá dạng `fish[0].quantity`.

```

`tank.tasks` là danh sách `task` của bể (không có endpoint liệt kê theo bể); lịch không gắn bể lấy bằng `GET /api/tasks/general`:

```
TaskRequest { tankId?, type, title, note?, repeatType, intervalDays?, timeOfDay: "HH:mm", startDate?: "yyyy-MM-dd",
              foodName?, waterChangePercent?, fertilizerMl? }
task        { id, tankId (null nếu không gắn bể), type, title, note, repeatType, intervalDays, timeOfDay, startDate,
              foodName, waterChangePercent, fertilizerMl, enabled, nextDueAt, createdAt, updatedAt }
```

Chỉ ô riêng khớp `type` được lưu. Lỗi validation theo khoá `tankId` (không phải bể của người dùng thì `404`), `title`, `waterChangePercent`, `fertilizerMl`, `foodName`, `intervalDays`, `startDate`.

```
POST   /api/tasks                   TaskRequest -> 201 task (tankId bỏ trống = không gắn bể)
GET    /api/tasks/general          -> [task] (lịch không gắn bể của người dùng)
GET    /api/tasks/{taskId}         -> task
PUT    /api/tasks/{taskId}         TaskRequest -> task (đổi tankId được)
PATCH  /api/tasks/{taskId}/enabled { enabled } -> task
DELETE /api/tasks/{taskId}         -> 204 (nhật ký của lịch được giữ, task_id thành null)
POST   /api/tasks/{taskId}/complete -> task (đã có nextDueAt mới; lịch tắt: 409)
POST   /api/tasks/{taskId}/snooze   -> task (đã lùi 1 ngày; lịch tắt: 409)
GET    /api/tanks/{id}/logs?limit=50 -> [careLog]   (mới nhất trước; bể của người khác: 404)
GET    /api/tasks/general/logs?limit=50 -> [careLog] (nhật ký của lịch không gắn bể)

GET    /api/today                  -> { due: [item], upcoming: [item] }
       // careLog { id, tankId (null nếu không gắn bể), taskId (null nếu đã xoá lịch), taskTitle, result, dueAt, actedAt }
       // item { id, tankId, tankName (null = Việc chung), type, title, note, repeatType, timeOfDay, foodName,
       //        waterChangePercent, fertilizerMl, nextDueAt }
GET    /api/notifications?limit=50 -> [notification]
GET    /api/notifications/unread-count -> { count }
POST   /api/notifications/read-all   -> 204 (chỉ đổi UNREAD thành READ)
POST   /api/notifications/{id}/read  -> 204 (thông báo của người khác: 404)
       // notification { id, taskId, message, status: "UNREAD"|"READ"|"RESOLVED", dueAt, createdAt }; limit mặc định 50, tối đa 100

GET    /api/push/public-key        -> { publicKey }
POST   /api/push/subscribe         { endpoint, keys: { p256dh, auth } }
DELETE /api/push/subscribe         { endpoint }

POST   /api/feedback               { message } -> 201 không có nội dung (message không rỗng sau khi bỏ khoảng trắng đầu cuối, tối đa 2000 ký tự; lỗi theo khoá `message`); chỉ ghi, không có API đọc lại
```

Mã trạng thái: 400 (validation), 401 (chưa đăng nhập/token sai), 404 (không thấy hoặc không thuộc user), 409 (email đã tồn tại), 429 (thử đăng nhập/đăng ký/quên mật khẩu quá nhiều lần).

## 9. Bảo mật và phi chức năng

- Gửi email đặt lại mật khẩu qua API Send v3.1 của Mailjet (HTTP, JDK `HttpClient`, không thêm thư viện; không dùng SMTP vì Railway chặn cổng SMTP ở gói thấp). Cấu hình bằng biến môi trường `MAILJET_API_KEY`, `MAILJET_SECRET_KEY`, `MAIL_SENDER_EMAIL` (địa chỉ gửi đã xác minh trên Mailjet), `APP_URL` (địa chỉ công khai của web, dùng dựng liên kết, ví dụ `https://fish-caring.vercel.app`) và tuỳ chọn `MAIL_SENDER_NAME` (mặc định "Fish Caring"). Đặt cả bốn biến bắt buộc hoặc không biến nào: không đặt thì app vẫn chạy nhưng không gửi email (log cảnh báo), đặt thiếu thì app không khởi động. Khoá API không được đưa vào git hay log
- Mã đặt lại mật khẩu: 32 byte ngẫu nhiên (`SecureRandom`, base64url), chỉ lưu SHA-256 của mã; hai route `forgot-password` và `reset-password` tính chung giới hạn thử lại theo IP như đăng nhập/đăng ký (mục trên)
- Mật khẩu băm BCrypt; JWT ký HS256 bằng `JWT_SECRET` (từ biến môi trường, tối thiểu 32 ký tự); CORS chỉ cho origin của FE
- Mọi truy vấn dữ liệu luôn lọc theo user đang đăng nhập
- Không ghi log mật khẩu, token, khoá push, endpoint push
- `endpoint` push do người dùng gửi rồi server gọi tới, nên chống SSRF: chỉ nhận URL `https` (tối đa 512 ký tự, cổng mặc định, không có user/password), host là tên miền công khai (không phải địa chỉ IP, `localhost`, `*.local`, `*.internal`) và **phân giải ra địa chỉ công khai** (không loopback, private, link-local, CGNAT, multicast, IPv6 ULA); kiểm tra lúc đăng ký và lại ngay trước khi gửi. Khoá `p256dh` phải là điểm P-256 hợp lệ 65 byte, `auth` 16 byte
- Giới hạn tốc độ đăng nhập/đăng ký: tối đa 20 lần mỗi địa chỉ IP và mỗi route trong 15 phút (`AuthRateLimitFilter`, đếm trong bộ nhớ của một instance), vượt thì trả `429 TOO_MANY_REQUESTS` kèm `Retry-After`. Chỉnh bằng `RATE_LIMIT_MAX_ATTEMPTS`, `RATE_LIMIT_WINDOW_MINUTES`, tắt bằng `RATE_LIMIT_ENABLED=false`. Sau proxy của host, backend đọc IP thật từ `X-Forwarded-For` (`server.forward-headers-strategy=native`)
- Tải nhanh trên mạng di động; service worker chỉ xử lý push, không cache gì (kể cả tài nguyên tĩnh)
- Truy cập cơ bản: nhãn cho nút icon, tương phản đủ ở cả sáng và tối
- Không tracking bên thứ ba
- Cấu hình FE qua file `.env` (mẫu `fe/.env.example`; `fe/.env.local` bị git bỏ qua, không commit `.env.production`): `VITE_API_BASE_URL` (địa chỉ backend không kèm `/api`; chỉ `axiosClient` ghép thành `API_URL = <địa chỉ>/api`, service chỉ khai báo đường dẫn tài nguyên như `/auth/login`; trống hoặc giá trị lạ thì dùng `/api` cùng domain qua dev proxy) và `VITE_API_PROXY` (chỉ cho dev server, mặc định `http://localhost:8080`). Giá trị được ghi vào bản build nên đổi rồi phải build lại; không đặt bí mật vào biến `VITE_`. Gọi thẳng domain khác cần `CORS_ALLOWED_ORIGIN` của BE chứa domain của FE

## 10. Test case nghiệp vụ

`ScheduleCalculator` (unit test thuần, dùng `Clock` cố định theo giờ Việt Nam):
1. Tạo `DAILY` 08:00 lúc 07:00 -> hôm nay 08:00; lúc 09:00 -> ngày mai 08:00
2. Hoàn thành `DAILY` đúng giờ -> ngày mai cùng giờ
3. Hoàn thành `DAILY` trễ 3 ngày -> ngày mai (tính từ `now`), không dồn lịch
4. Hoàn thành `EVERY_N_DAYS` n=7 -> +7 ngày kể từ ngày hoàn thành
5. Hoàn thành `ONCE` -> `enabled = false`
6. Hoãn: `nextDueAt` +1 ngày, giữ nguyên giờ; hoãn khi đã quá hạn nhiều ngày vẫn ra một mốc ở tương lai
7. Hoãn không làm đổi `repeatType`/`timeOfDay`

Service/controller:
8. Thông báo tạo đúng 30 phút trước giờ hẹn (còn 30 phút thì tạo, 30 phút 1 giây thì chưa); scheduler chạy hai lần liên tiếp chỉ tạo một thông báo cho mỗi (task, dueAt)
9. Lịch bị tắt không sinh thông báo
10. Hoàn thành/hoãn chuyển thông báo sang `RESOLVED`
11. User A gọi id tank/task/notification của user B nhận 404
12. Đăng ký trùng email nhận 409; đăng nhập sai nhận 401 với thông báo chung
13. Tên bể trùng vẫn được tạo; cá mới thêm luôn đứng đầu danh sách sau khi lưu
14. Tạo lịch không gắn bể (`tankId` bỏ trống) thành công và chỉ xuất hiện ở `GET /api/tasks/general` của đúng người đó; đổi bể gắn kèm (bể ↔ không gắn bể) giữ nguyên `nextDueAt`; xoá bể không xoá lịch không gắn bể
15. User A không xem, sửa, bật/tắt, xoá được lịch không gắn bể của user B, và không gắn lịch của mình vào bể của user B (`404`)
16. Ô ngày nhận `dd/MM/yyyy`, tự thêm dấu `/`, từ chối ngày không có thật (30/02, 29/02 năm không nhuận) và gửi lên server dạng `yyyy-MM-dd`
17. Hoàn thành/hoãn lịch tắt trả 409 và không ghi nhật ký; hoàn thành lịch không gắn bể ghi nhật ký không có bể và xuất hiện ở `GET /api/tasks/general/logs`
18. `GET /api/today` chia đúng nhóm theo `now` và 00:00 ngày mai, bỏ lịch tắt và lịch của người khác
19. Mã hoá push khớp **từng byte với vector mẫu RFC 8291**; token VAPID là ES256 với `aud` là origin của push service, `exp` không quá 24 giờ và chữ ký xác minh được bằng khoá công khai
20. Push gửi tới mọi thiết bị của đúng người nhận thông báo (không gửi người khác), chỉ cho thông báo mới tạo (chạy lại không gửi trùng); `404`/`410` xoá đúng subscription; lỗi một thiết bị không chặn thiết bị khác; chưa cấu hình VAPID thì không gửi
21. Đăng ký push: ghi đè cùng endpoint, chuyển sang người dùng mới, từ chối endpoint `http`/IP/nội bộ (SSRF) và khoá sai độ dài; user B không xoá được thiết bị của user A
23. Quên mật khẩu: email lạ và email có tài khoản đều nhận `204` y hệt nhau; chỉ email có tài khoản mới có dòng trong `password_reset_tokens` (chỉ lưu hash) và email gửi đi; yêu cầu thứ hai trong 1 phút bị bỏ qua; liên kết mới thay liên kết cũ
24. Đặt lại mật khẩu: liên kết hợp lệ đổi được mật khẩu (đăng nhập bằng mật khẩu mới được, mật khẩu cũ thì không) và chỉ dùng được một lần; liên kết hết hạn, lạ hoặc đã dùng trả `400 INVALID_RESET_TOKEN`; mật khẩu quá ngắn trả 400 mà không tiêu mã; liên kết của A không đổi được mật khẩu của B; xoá user thì xoá mã của họ
25. Ô "Nhập lại mật khẩu" ở màn đăng ký và đặt lại mật khẩu: bỏ trống hoặc không khớp thì báo lỗi ngay cạnh ô và không gọi API
22. Giờ nhắc chọn bằng khung hai cột cuộn (giờ 00 đến 23, phút bước 5, thêm phút lẻ nếu lịch cũ có), chỉ áp dụng khi bấm "Xong" (bấm "Huỷ" giữ giờ cũ), chọn được bằng chạm và phím mũi tên, gửi lên server đúng `HH:mm`; không dùng ô giờ của trình duyệt (không AM/PM)

## 11. Milestone MVP1 (nhánh `feature/mvp1`)

Mỗi milestone là một nhóm commit nhỏ, mỗi commit một mối quan tâm. Milestone chỉ được coi là xong khi đạt đủ "Tiêu chí hoàn thành" và qua Definition of done trong `CLAUDE.md`. Làm tuần tự: milestone sau dựa vào milestone trước. Mỗi milestone có thể demo được trên máy dev.

Trạng thái: `[x]` xong, `[ ]` chưa làm.

### [x] M0. Khởi tạo tài liệu và cấu trúc
- Phạm vi: `CLAUDE.md`, `docs/spec.md`, thư mục `be/` và `fe/`, `.gitignore`, `.env.example`, `docker-compose.yml`, README
- Tiêu chí hoàn thành: đã commit và mở PR #1

### [x] M1. Scaffold BE và FE
- Phạm vi: Spring Boot 4 (Java 21, Maven, Spring JDBC, Flyway, Security, Validation, MySQL); Vite + React 19 + TypeScript + Tailwind + Redux Toolkit + React Router + Vitest
- Tiêu chí hoàn thành: `./mvnw verify` pass; `npm run lint`, `typecheck`, `test`, `build` pass; FE hiện trang chủ và 404

### [x] M2. Cơ sở dữ liệu và nền tảng BE
- Phạm vi: Flyway `V1__init.sql` tạo đủ bảng ở mục 6; entity và repository JDBC (`JdbcClient`); `@RestControllerAdvice` với một dạng lỗi chung (mục 8); cấu hình CORS; kết nối MySQL thật qua `docker compose`
- Tiêu chí hoàn thành: `docker compose up -d` rồi chạy BE thì Flyway tự tạo bảng; `GET /actuator/health` trả `UP`; test repository (chạy SQL thật trên H2) pass
- Không gồm: bất kỳ API nghiệp vụ nào

### [x] M3. Đăng ký, đăng nhập
- Phạm vi BE: `POST /api/auth/register`, `POST /api/auth/login`, `GET/PATCH /api/me`; BCrypt, JWT filter, mọi route còn lại yêu cầu đăng nhập
- Phạm vi FE: trang `/login`, `/register`, slice `auth`, API client gắn JWT, 401 thì về `/login`, route bảo vệ, đăng xuất ở `/settings`, khung điều hướng đáy màn hình
- Tiêu chí hoàn thành: đăng ký rồi đăng nhập được trên trình duyệt, tải lại trang vẫn giữ phiên, gọi API không token nhận 401; test mục 10 số 12 pass

### [x] M4. Quản lý bể
- Phạm vi BE: CRUD `/api/tanks` (gồm danh sách cá), các giới hạn dữ liệu (mục 4.3), `taskCount` và `nextDueAt` trong danh sách bể, nhập kích thước (dài, rộng, cao) hoặc thể tích với thể tích do server tính (migration `V2`, bỏ loại bể), mọi truy vấn lọc theo user
- Phạm vi FE: `/tanks`, `/tanks/new`, `/tanks/:id`, `/tanks/:id/edit`, slice `tanks`, hộp thoại xác nhận xoá, trạng thái rỗng/tải/lỗi
- Tiêu chí hoàn thành: tạo, sửa, xoá bể và cá trong bể trên điện thoại (390px); user A không truy cập được bể của user B (404); test mục 10 số 11 và 13 pass

### [x] M5. Lịch chăm và `ScheduleCalculator`
- Phạm vi BE: lớp thuần `ScheduleCalculator` (`firstDue`, `nextAfterComplete`, `snooze`) theo mục 4.2; `POST /api/tasks`, `GET /api/tasks/{id}`, `GET /api/tasks/general`, `PUT/PATCH/DELETE /api/tasks/{id}`, `tasks` trong chi tiết bể, ô riêng theo loại việc (migration `V3`), lịch không gắn bể và đổi bể gắn kèm (migration `V4`), không giới hạn số lịch
- Phạm vi FE: danh sách lịch trong chi tiết bể và mục "Việc chung" ở `/tanks`, form lịch chăm (mục 5.4) với ô "Gắn với" và dòng xem trước "Lần nhắc đầu tiên", ô ngày `dd/MM/yyyy`, bật/tắt nhanh, slice `tasks`
- Đã chốt cho lịch không gắn bể: nhật ký hiện ở mục "Lịch sử" trong "Việc chung" ở `/tanks`; thẻ ở trang Hôm nay và nội dung thông báo (M7) ghi "Việc chung" thay cho tên bể
- Tiêu chí hoàn thành: tạo được ba kiểu lặp `DAILY`, `EVERY_N_DAYS`, `ONCE` và `nextDueAt` đúng theo giờ Việt Nam; test mục 10 số 1 đến 7 pass (đây là phần quan trọng nhất cần test kỹ)

### [x] M6. Hoàn thành, tạm hoãn, trang Hôm nay, lịch sử
- Phạm vi BE: `POST /api/tasks/{id}/complete`, `POST /api/tasks/{id}/snooze`, ghi `CareLog` (migration `V5`: nhật ký có `user_id`), `GET /api/today`, `GET /api/tanks/{id}/logs`, `GET /api/tasks/general/logs`
- Phạm vi FE: trang `/` (Hôm nay) với nhóm "Đến giờ / Quá hạn" và "Sắp tới hôm nay", nút "Hoàn thành" và "Hoãn đến mai", mục "Lịch sử chăm" trong chi tiết bể và "Lịch sử" trong "Việc chung", slices `today` và `logs`
- Tiêu chí hoàn thành: bấm Hoàn thành thì `nextDueAt` chuyển sang lần kế tiếp đúng quy tắc, bấm Hoãn thì lùi đúng 1 ngày giữ giờ, mỗi hành động có một dòng nhật ký; việc `ONCE` hoàn thành thì tự tắt

### [x] M7. Thông báo trong app
- Phạm vi BE: scheduler `@Scheduled` mỗi phút tạo `notifications` **trước 30 phút** khi gần tới giờ hẹn (không trùng theo `task_id` + `due_at`, lịch tắt không sinh), `GET /api/notifications`, `unread-count`, `read-all`, `{id}/read`; hoàn thành/hoãn chuyển thông báo sang `RESOLVED`
- Phạm vi FE: trang `/notifications`, chuông/chấm số chưa đọc ở thanh điều hướng, polling 60 giây khi tab mở, slice `notifications`
- Tiêu chí hoàn thành: tạo lịch hẹn sau 31 phút thì sau 1 đến 2 phút có đúng 1 thông báo trong app (trước giờ hẹn 30 phút); hoãn thì thông báo mới xuất hiện 30 phút trước giờ hẹn mới (ngày mai); test mục 10 số 8 đến 10 pass

### [x] M8. PWA và Web Push
- Phạm vi BE: đọc khoá VAPID từ biến môi trường (có công cụ `VapidKeyGenerator` để tạo), `GET /api/push/public-key`, `POST/DELETE /api/push/subscribe`, gửi push khi tạo thông báo, xoá subscription khi push trả 404/410
- Phạm vi FE: `manifest`, icon, service worker (`push`, `notificationclick` mở `/`), nút "Bật/Tắt thông báo" ở `/settings` và banner ở Hôm nay, hướng dẫn cài vào Màn hình chính cho iOS, ẩn nút khi trình duyệt không hỗ trợ
- Tiêu chí hoàn thành: trên Chrome (desktop hoặc Android) nhận được push khi đến giờ kể cả đóng tab; bấm thông báo mở trang Hôm nay. iOS chỉ kiểm thử được khi có HTTPS và đã cài PWA (kiểm thử iOS có thể làm sau khi triển khai)

### [x] M9. Hoàn thiện và phát hành bản thử
- Phạm vi: rà mobile 390px và chế độ sáng/tối, trạng thái rỗng/tải/lỗi mọi màn hình, trang 404, README hướng dẫn chạy từ đầu, GitHub Actions CI (BE `verify`, FE lint/typecheck/test/build), rà bảo mật mục 9
- Tiêu chí hoàn thành: người mới clone repo chạy được toàn bộ theo README; CI xanh; đi hết luồng của mục 1 (đăng ký, tạo bể, đặt lịch, nhận thông báo, hoàn thành/hoãn) không lỗi; không còn lỗi console; PR `feature/mvp1` sẵn sàng merge vào `main`

Triển khai: FE trên Vercel (thư mục gốc `fe`, `fe/vercel.json`), gọi thẳng domain backend qua `VITE_API_BASE_URL`; backend chạy ở host khác (khuyến nghị Railway: backend dùng `be/Dockerfile`, kèm MySQL của Railway; xem README). Các trang ngoài Hôm nay/Đăng nhập/Đăng ký được tải theo nhu cầu (`React.lazy`) để bản đầu nhẹ. CI GitHub Actions có hai job `frontend` và `backend`.

### Thứ tự và phụ thuộc

`M2 -> M3 -> M4 -> M5 -> M6 -> M7 -> M8 -> M9`. Có thể bỏ M8 ra bản sau nếu cần ra mắt sớm, vì M7 đã đủ để dùng được (người dùng phải mở app để thấy thông báo); khi đó lời hứa "nhận thông báo trên điện thoại" của mục 1 chưa đạt.

## 12. Quyết định đã chốt

- **Kiến trúc:** monolith Spring Boot + MySQL; FE React tách riêng trong `fe/`, giao tiếp qua REST
- **Truy cập DB:** không dùng JPA; dùng Spring `JdbcClient` với SQL viết tay, khoá chính `BIGINT AUTO_INCREMENT`
- **UI FE:** shadcn/ui trên Tailwind, quy chuẩn UI/UX chi tiết ở `fe/CLAUDE.md`; quy chuẩn BE ở `be/CLAUDE.md`
- **Auth:** email + mật khẩu, JWT, quên mật khẩu qua email (Mailjet, liên kết một lần hết hạn sau 30 phút); chưa có xác thực email/OAuth
- **State FE:** Redux Toolkit (không dùng TanStack Query)
- **Thông báo:** PWA + Web Push và danh sách thông báo trong app; chưa làm native app; email chỉ dùng cho đặt lại mật khẩu
- **Hoãn:** MVP chỉ có một mức "hoãn đến mai" (+1 ngày, giữ giờ)
- **Lịch:** chỉ có `DAILY`, `EVERY_N_DAYS`, `ONCE`; chưa có lịch theo thứ trong tuần hay nhiều mốc giờ trong ngày
- **Dữ liệu cá:** nhập tay (tên loài + số lượng + còn sống/đã chết), chưa có thư viện loài
- **Bể:** cho phép trùng tên bể, không giới hạn số bể mỗi người dùng; bể mới tạo và cá mới thêm hiển thị lên trước
- **Không có "loại bể"** (bỏ để giao diện đỡ rối). Kích thước bể nhập theo thể tích hoặc theo dài, rộng, cao; thể tích có 1 chữ số thập phân và do server tính khi có kích thước
- **Web Push:** tự cài mã hoá và ký VAPID bằng JDK + Nimbus, không thêm thư viện; PWA chỉ để cài được và nhận push, không cache offline; chưa cấu hình VAPID thì push tắt êm; `endpoint` chỉ nhận `https` tới địa chỉ công khai; đăng xuất huỷ đăng ký push của thiết bị
- **Thông báo trong app:** tạo trước 30 phút khi gần tới giờ hẹn (hằng số), một thông báo cho mỗi lần hẹn; thành đã xử lý khi hoàn thành, hoãn, tắt/bật lại hoặc sửa thời gian của lịch; chấm số chưa đọc cập nhật bằng polling 60 giây khi tab hiển thị
- **Hoàn thành/hoãn:** chỉ lịch đang bật (tắt thì 409), được làm cả khi chưa đến giờ (hoàn thành sớm tính từ ngày hẹn, hoãn cộng 1 ngày giữ giờ); nhật ký là ảnh chụp lúc ghi và có chủ riêng; trang Hôm nay chia "Đến giờ / Quá hạn" và "Sắp tới hôm nay" (đến 00:00 ngày mai)
- **Lịch không gắn bể:** lịch chăm có thể không thuộc bể nào ("Việc chung", ví dụ thay nước cho trùn chỉ); lịch có chủ riêng (`user_id`) và đổi bể gắn kèm được
- **Ô ngày và ô giờ:** ngày gõ và hiển thị `dd/MM/yyyy`; giờ chọn bằng hai cột cuộn (giờ 00 đến 23, phút bước 5) và hiển thị `HH:mm` 24 giờ, không AM/PM (không theo ngôn ngữ trình duyệt)
- **Lịch chăm:** giữ "loại việc" kèm một ô riêng không bắt buộc cho từng loại (thức ăn, % nước, ml phân nước); không giới hạn số lịch mỗi bể; lịch một lần phải ở tương lai
- **Múi giờ:** toàn hệ thống dùng giờ Việt Nam (UTC+7) cố định, lưu `LocalDateTime`; không có múi giờ theo người dùng
- **Giao diện:** phong cách tươi sáng, gần gũi: xanh biển làm màu chính, mỗi loại việc có biểu tượng và màu riêng (cho ăn, thay nước, bón phân, khác), mỗi bể có màu đại diện; bo góc lớn, phông hệ thống (không thêm thư viện phông). Màu khai báo ở token trong `fe/src/index.css`, cặp chữ/nền đạt tỉ lệ tương phản từ 4,5:1 ở cả sáng và tối. Trang Hôm nay có phần đầu (ngày, lời chào, số việc), nút "Thêm lịch" nổi và hướng dẫn 3 bước cho người dùng mới; chi tiết bể chia tab Lịch chăm / Cá / Lịch sử; form có nhóm thẻ, ô chọn loại việc bằng biểu tượng, nút chọn nhanh giờ nhắc và thanh Lưu/Huỷ dính đáy
