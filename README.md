# Fish Caring

Web app nhắc lịch chăm sóc bể cá / thủy sinh tại nhà: cho ăn, thay nước, bón phân. Thông báo tới điện thoại qua PWA + Web Push.

- Yêu cầu và thiết kế: [docs/spec.md](docs/spec.md)
- Quy ước làm việc cho AI/dev: [CLAUDE.md](CLAUDE.md), [be/CLAUDE.md](be/CLAUDE.md), [fe/CLAUDE.md](fe/CLAUDE.md)

## Stack

- Backend `be/`: Java 21, Spring Boot 4 (monolith), Maven, Spring JDBC (`JdbcClient`), Flyway, MySQL 8
- Frontend `fe/`: React, Vite, TypeScript, Tailwind, Redux Toolkit

## Trạng thái

MVP1 đã xong toàn bộ milestone M0 đến M9 (xem mục 11 của [docs/spec.md](docs/spec.md)): đăng ký/đăng nhập, quản lý bể và cá, lịch chăm, trang Hôm nay (hoàn thành/tạm hoãn), lịch sử, thông báo trong app, PWA + Web Push, giới hạn tốc độ đăng nhập, CI. Phần còn lại là triển khai (xem mục bên dưới).

## Chạy local

1. Tạo database MySQL 8 và user (dùng `docker compose` ở thư mục gốc, hoặc MySQL có sẵn):

   ```powershell
   copy .env.example .env   # điền giá trị cho các biến MYSQL_*, rồi chạy:
   docker compose up -d
   ```

2. Chạy backend (Flyway tự tạo bảng ở lần chạy đầu). Đặt biến môi trường khớp với database ở bước 1:

   ```powershell
   cd be
   $env:DB_URL = "jdbc:mysql://localhost:3306/fishcaring"
   $env:DB_USERNAME = "<user>"
   $env:DB_PASSWORD = "<password>"
   $env:JWT_SECRET = "<chuỗi ngẫu nhiên >= 32 ký tự>"
   .\mvnw spring-boot:run
   ```

   `JWT_SECRET` là bắt buộc (thiếu hoặc quá ngắn thì backend không khởi động). Sinh nhanh một giá trị ngẫu nhiên:

   ```powershell
   $b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
   ```

   Kiểm tra: `http://localhost:8080/actuator/health` trả `{"status":"UP"}`. Cổng 8080 bận thì đặt `$env:SERVER_PORT = "8089"` (và khi chạy frontend đặt `$env:VITE_API_PROXY = "http://localhost:8089"`). Backend chỉ cho phép CORS từ `http://localhost:5173`; nếu frontend chạy ở cổng khác thì đặt `$env:CORS_ALLOWED_ORIGIN` cho khớp. Muốn mở web từ điện thoại cùng Wifi (`http://<IP máy tính>:5173`), cho phép nhiều địa chỉ, ngăn cách bằng dấu phẩy: `$env:CORS_ALLOWED_ORIGIN = "http://localhost:5173,http://192.168.0.104:5173"`. Lưu ý: qua `http://` thường, điện thoại xem được giao diện nhưng không bật được push (cần HTTPS).

3. Chạy frontend:

   ```powershell
   cd fe
   npm install
   npm run dev
   ```

   Cấu hình frontend nằm trong `fe/.env.example` (sao chép thành `fe/.env.local`, file này git bỏ qua). Chỉ có hai biến:

   | Biến | Dùng khi | Ý nghĩa |
   |---|---|---|
   | `VITE_API_PROXY` | chỉ khi chạy `npm run dev` | nơi dev server chuyển `/api` tới (mặc định `http://localhost:8080`). Đặt trong `fe/.env.local` thì khỏi gõ `$env:VITE_API_PROXY` mỗi lần; biến đặt trong shell vẫn thắng |
   | `VITE_API_BASE_URL` | khi build, mọi môi trường | địa chỉ backend, **không kèm `/api`** (`axiosClient` ghép thành `<địa chỉ>/api`). Để trống = `/api` trên cùng domain (dev proxy). Đặt thành `https://api.ten-mien.com` để gọi thẳng backend ở domain khác |

   Lưu ý: `VITE_API_BASE_URL` được ghi vào bản build, nên đổi giá trị rồi phải build/deploy lại. Trên Vercel đặt nó ở Project Settings, Environment Variables, không tạo `.env.production` trong repo. Khi gọi thẳng domain khác thì backend phải có `CORS_ALLOWED_ORIGIN` chứa domain của web, và domain đó phải là HTTPS thì điện thoại mới bật được thông báo đẩy. Chỉ biến bắt đầu bằng `VITE_` lọt vào trình duyệt, nên không đặt bí mật vào đây.

4. (Không bắt buộc) Bật thông báo đẩy Web Push: tạo cặp khoá VAPID rồi đặt các biến môi trường trước khi chạy backend. Không đặt thì backend vẫn chạy bình thường và thông báo chỉ hiện trong app.

   ```powershell
   cd be
   .\mvnw -q compile
   java -cp target/classes com.fishcaring.service.VapidKeyGenerator   # in ra VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY, VAPID_SUBJECT
   $env:VAPID_PUBLIC_KEY = "<khoá công khai>"
   $env:VAPID_PRIVATE_KEY = "<khoá bí mật>"
   $env:VAPID_SUBJECT = "mailto:ban@example.com"
   ```

   Đặt cả ba biến hoặc không biến nào (thiếu một hoặc khoá sai thì backend không khởi động). Đổi khoá thì mọi thiết bị đã bật cần bật lại. Khoá bí mật không được đưa vào git.

   Lưu ý khi thử trên điện thoại: service worker và push chỉ chạy trên `localhost` hoặc **HTTPS**. Mở bằng `http://<IP mạng LAN>:5173` thì không bật được thông báo; cần một đường hầm HTTPS (tunnel) hoặc bản triển khai thật. iPhone/iPad (iOS 16.4 trở lên) chỉ nhận push sau khi thêm app vào Màn hình chính.

Test backend: `cd be; .\mvnw verify` (chạy trên H2, không cần MySQL).

## CI và triển khai

**CI** (`.github/workflows/ci.yml`) chạy trên mỗi pull request và khi push vào `main`, gồm hai job: `frontend` (lint, typecheck, test, build) và `backend` (`mvnw verify` trên H2). Không cần secret.

5. (Không bắt buộc) Bật email "Quên mật khẩu": app gửi liên kết đặt lại mật khẩu qua Mailjet (gói miễn phí 6.000 email mỗi tháng, tối đa 200 mỗi ngày). Không đặt thì backend vẫn chạy, chỉ là chức năng này không gửi được email.

   1. Tạo tài khoản tại mailjet.com (gói Free), vào Sender domains & addresses, thêm và xác minh một **địa chỉ email gửi** (Mailjet gửi thư xác nhận tới địa chỉ đó).
   2. Vào Account settings, REST API, lấy **API Key** và **Secret Key**.
   3. Đặt các biến môi trường trước khi chạy backend (đặt cả bốn hoặc không biến nào, thiếu một thì backend không khởi động):

   ```powershell
   $env:MAILJET_API_KEY = "<API key>"
   $env:MAILJET_SECRET_KEY = "<Secret key>"
   $env:MAIL_SENDER_EMAIL = "<địa chỉ email gửi đã xác minh>"
   $env:APP_URL = "http://localhost:5173"
   ```

   `APP_URL` là địa chỉ web mà liên kết trong email dẫn tới. API key không được đưa vào git.

**Triển khai (Vercel + Railway).** Vercel chỉ host frontend; backend Spring Boot cần chạy liên tục (bộ lập lịch thông báo chạy mỗi phút), nên không dùng gói "ngủ khi không có truy cập". Chi phí ước tính: Vercel Hobby miễn phí, Railway Hobby khoảng 5 USD/tháng (gồm cả MySQL); xem lại trang giá trước khi nâng cấp. Không cần mua tên miền: `*.vercel.app` và `*.up.railway.app` đã có HTTPS.

1. **Sinh khoá bí mật** (chạy trên máy bạn, không commit):
   - `JWT_SECRET`: lệnh PowerShell ở mục "Chạy local".
   - Cặp khoá VAPID: `cd be; .\mvnw -q compile; java -cp target/classes com.fishcaring.service.VapidKeyGenerator`.
2. **Railway, backend:** New Project, Deploy from GitHub repo, chọn repo này; ở Settings của service đặt **Root Directory** là `be` (Railway tự dùng `be/Dockerfile`). Trong Networking bấm Generate Domain để lấy địa chỉ HTTPS. Health check path: `/actuator/health`.
3. **Railway, MySQL:** trong cùng project, New, Database, MySQL. Rồi ở service backend, tab Variables, thêm (cú pháp `${{...}}` là tham chiếu biến của service MySQL, tên service MySQL của bạn có thể khác):

   | Biến | Giá trị |
   |---|---|
   | `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}` |
   | `DB_USERNAME` | `${{MySQL.MYSQLUSER}}` |
   | `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
   | `JWT_SECRET` | chuỗi ngẫu nhiên từ 32 ký tự, giữ cố định |
   | `CORS_ALLOWED_ORIGIN` | `https://<app>.vercel.app` (địa chỉ Production của Vercel, không có dấu `/` ở cuối) |
   | `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` | khoá ở bước 1, `mailto:email-của-bạn` |
   | `MAILJET_API_KEY`, `MAILJET_SECRET_KEY`, `MAIL_SENDER_EMAIL`, `APP_URL` | (cho "Quên mật khẩu") API key và Secret key Mailjet, email gửi đã xác minh trên Mailjet, `https://<app>.vercel.app`. Bỏ trống cả bốn thì không gửi được email |

   Flyway tự tạo bảng ở lần chạy đầu. Railway tự đặt `PORT`, backend đã đọc biến này. Không đặt `VITE_*` hay bí mật nào khác vào repo.
4. **Vercel:** project đã có, kiểm tra **Root Directory** là `fe`, rồi ở Settings, Environment Variables đặt `VITE_API_BASE_URL=https://<domain-railway>` (không kèm `/api`, không có dấu `/` ở cuối) cho môi trường Production, rồi Redeploy. `fe/vercel.json` đã lo việc mở thẳng các đường dẫn như `/tanks` và không cache `sw.js`.
5. Merge vào `main` là lên Production, mỗi PR có một địa chỉ Preview. Đăng nhập trên Preview bị CORS chặn trừ khi thêm địa chỉ đó vào `CORS_ALLOWED_ORIGIN` (ngăn cách bằng dấu phẩy).
6. **GitHub:** Settings, Branches, thêm rule cho `main`: bắt buộc pull request và hai check `frontend`, `backend`.
7. **Kiểm tra sau triển khai:** mở `https://<domain-railway>/actuator/health` thấy `UP`; đăng ký, tạo bể, đặt lịch, F5 ở `/tanks`; trên iPhone thêm vào Màn hình chính rồi bật thông báo ở Cài đặt; chờ thông báo đến giờ (đặt lịch gần giờ hiện tại).

**Lưu ý vận hành.** Giới hạn đăng nhập/đăng ký (20 lần mỗi IP trong 15 phút) đếm trong bộ nhớ, nên chỉ đúng khi chạy một instance backend; chạy nhiều instance thì cần chuyển sang kho dùng chung. Dữ liệu nằm trong MySQL của Railway: bật sao lưu hoặc xuất dump định kỳ. Ảnh Docker chưa được build thử trong môi trường phát triển; lần deploy đầu hãy xem log build trên Railway.
