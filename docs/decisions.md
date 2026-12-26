# Quyết định ngoài đặc tả

Ghi những chỗ `docs/SRS.md` chưa nói tới, hoặc nói hai cách khác nhau.

## P0

| Việc | Quyết định | Vì sao |
| --- | --- | --- |
| Thư viện ngoài bảng 2.3 | Thêm khi có lý do ghi ở đây | Mục 12.1 cấm, mục 2.3 cho phép nếu ghi lý do. Theo 2.3 vì NFR-MNT-02 và `npm test` cần công cụ mà bảng không có |
| Kiểm tra Java | Spotless với google-java-format | NFR-MNT-02 đòi CI kiểm định dạng |
| Kiểm tra giao diện | ESLint, typescript-eslint, Prettier, Vitest, jsdom, Testing Library | NFR-MNT-02 và lệnh `npm test` trong `CLAUDE.md` |
| TypeScript 6.0, chưa lên 7 | Giữ `~6.0` | typescript-eslint 8.77 chỉ hỗ trợ dưới 6.1 |
| PostgreSQL 18 | Dùng cho cả compose và test | Đặc tả đòi 17 trở lên. Flyway 12.11 mới được kiểm chứng đến 18 và cảnh báo khi chạy với 19 |
| Mã lỗi thiếu ở phụ lục B (403, 405, 413, 415, 500) | Dùng tên trạng thái HTTP, ví dụ `METHOD_NOT_ALLOWED` | Một quy tắc cho mọi trường hợp, không phải đặt thêm mã |
| Giao diện gọi máy chủ | Đường dẫn tương đối; nginx và Vite chuyển tiếp `/api` và `/actuator/health` | Phụ lục D không có biến cho địa chỉ API. Cùng một miền nên cookie `SameSite=Strict` ở P1 chạy được |
| `traceId` | Bộ lọc tự sinh, đưa vào MDC | Đủ cho 7.1 và NFR-OPS-01, chưa cần thư viện tracing |
| Tài liệu API | Mở công khai | Chỉ lộ cấu trúc, không lộ dữ liệu. Tắt được bằng `springdoc.api-docs.enabled=false` khi triển khai thật ở P9 |
| Màn hình `/` | Trang trạng thái tạm | Mục 9.2 không có màn hình cho P0. Trang này nhường chỗ khi có màn hình thật |
| `scripts/send-webhook.sh` | Để đến P6 | Endpoint webhook thuộc P6 |
| Gốc kho mã | Dùng thư mục hiện tại thay cho `qlpt/` | Kho đã có tên `hostel-management-system` |

## P1

| Việc | Quyết định | Vì sao |
| --- | --- | --- |
| Thư viện ngoài bảng 2.3 | `@hookform/resolvers` | Cầu nối chính thức giữa React Hook Form và Zod, hai thư viện đã có trong bảng |
| Token trong email (mời, đặt lại mật khẩu) | Token tính từ mã dòng `one_time_tokens` và `JWT_SECRET` bằng HMAC-SHA256. `notifications.payload` chỉ chứa mã dòng. P8 tính lại token lúc gửi | Mục 6.2 chỉ cho lưu mã băm, còn email gửi sau vẫn cần token. Đọc được cơ sở dữ liệu cũng không dựng được liên kết |
| Email lời mời gửi lỗi thuộc chủ trọ nào | Đi theo `dedupe_key` → `one_time_tokens` → `tenants.owner_id` | P0 từng ghi là không có đường lọc. Ghi như vậy là sai, lược đồ đã đủ, không cần thêm cột |
| Đếm số lần đăng nhập sai | Trong bộ nhớ máy chủ | Lược đồ không có bảng cho việc này. Khởi động lại chỉ làm mất số đếm. Chạy từ hai máy chủ trở lên thì phải chuyển ra chỗ dùng chung |
| Chặn 15 phút tính từ đâu | Từ lần sai thứ năm. Đăng nhập đúng hoặc đặt lại mật khẩu thì xóa số đếm | Đặc tả không nói mốc |
| `JWT_SECRET` để trống | Máy chủ tự sinh khóa, dùng tới lần khởi động lại, và ghi cảnh báo. Ngắn hơn 32 byte thì không khởi động | Lệnh `docker compose up` vẫn chạy ngay mà kho mã không chứa khóa mặc định nào |
| Sai vai trò | 404, thân giống hệt mã không tồn tại | FR-AUTH-04 cấm 403 |
| Đường dẫn chưa khai báo quyền | Chỉ `OWNER` gọi được | Quên khai báo thì bị khóa, không bị hở |
| Mật khẩu dài | Tối đa 72 byte | BCrypt bỏ qua phần sau byte 72. Báo lỗi tốt hơn là lặng lẽ cắt |
| `register` và `accept-invite` | Trả thông tin tài khoản, không mở phiên. Giao diện tự đăng nhập ngay sau đó | Chỉ có một nơi mở phiên |
| Lời mời khi hồ sơ đã đổi email | `TOKEN_INVALID` | Chủ trọ sửa email vì gửi nhầm, nên người nhận email cũ không phải người thuê |
| Hai hồ sơ của cùng chủ trọ, cùng một tài khoản | `EMAIL_TAKEN` | Phụ lục A có `UNIQUE (owner_id, user_id)` |
| Sau khi đăng xuất hoặc đổi mật khẩu | Access token đã phát vẫn dùng được tới hết 15 phút | Bản chất của JWT. Muốn chặn ngay thì phải tra cơ sở dữ liệu ở mọi yêu cầu |
| Mất mạng đúng lúc đổi refresh token | Người dùng phải đăng nhập lại | Mỗi token chỉ dùng một lần. Cho dùng lại trong vài giây sẽ trái AT-02 |
| Màn hình quên mật khẩu | Nằm trong `/login` | Mục 9.2 không có đường dẫn riêng |
| Nút gửi lời mời | Làm ở P2 cùng màn hình `/tenants/:id` | P1 chưa có hồ sơ người thuê. API đã xong |
| Cổng 8080 của máy chủ | Chỉ mở cho chính máy đang chạy | Máy chủ tin địa chỉ IP do nginx chuyển tới. Gọi thẳng từ ngoài thì giả được IP để né chặn đăng nhập |
| Log của nginx | Không ghi `/invite/…` và `/reset-password/…` | Địa chỉ chứa token (NFR-PRI-03) |
| Thử trên điện thoại | Cần HTTPS | NFR-SEC-05 đòi cookie `Secure`. Trình duyệt chỉ miễn cho `localhost` |
| `APP_PUBLIC_URL` | Bắt đầu dùng từ P2 | P1 chưa dựng liên kết nào |

## Chờ chủ dự án quyết định

| Vấn đề | Cần quyết trước |
| --- | --- |
| Trigger `trg_lines_only_draft` ở phụ lục A chỉ xét hóa đơn đích. SQL trực tiếp vẫn chuyển được dòng từ hóa đơn đã phát hành sang bản nháp, và xóa được hóa đơn đã phát hành chưa có khoản trả. Đã thử trên PostgreSQL 17 và 19. Đề xuất: thêm migration V2 xét cả `OLD.invoice_id` và chặn `DELETE` hóa đơn khác `DRAFT` | P5 |
| FR-CONT-05 cho `move_out_date` từ `start_date`, phụ lục A đòi từ `billing_from`. Theo thứ tự ở mục 1.3 thì dùng `billing_from` | P4 |
| `forgot-password` không giới hạn số lần gọi. Từ khi email được gửi thật, người lạ có thể làm đầy hộp thư của người khác. Đề xuất: tối đa một email mỗi phút cho mỗi tài khoản | P8 |
