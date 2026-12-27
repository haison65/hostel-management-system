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

## P2

| Việc | Quyết định | Vì sao |
| --- | --- | --- |
| `ROOM_IN_MAINTENANCE`, AT-21, AT-30, AT-31 | Làm ở P4, P6 và P3 | Bảng 11.4 ghi chúng cạnh yêu cầu của P2, nhưng lập hợp đồng, webhook và cách tính tiền thuộc các giai đoạn đó theo mục 12.2 |
| Trùng mã phòng, tên dịch vụ, ngày hiệu lực của giá, tài khoản ngân hàng | `VALIDATION_ERROR` kèm tên trường | Phụ lục B không có mã riêng. Phát hiện bằng ràng buộc `UNIQUE`, không kiểm tra trước |
| `APP_ENCRYPTION_KEY` để trống | Máy chủ không khởi động. Riêng `docker compose` tự sinh khóa ở lần chạy đầu và giữ trong volume `backend-keys` | Khóa sinh lại sau mỗi lần khởi động như `JWT_SECRET` sẽ làm mất số giấy tờ và khóa webhook đã lưu. Kho mã vẫn không chứa khóa nào |
| Thêm cả dãy phòng | API nhận danh sách mã phòng. Giao diện đổi “P101 đến P110” thành danh sách. Trùng một mã thì không tạo phòng nào | Máy chủ không phải đoán cách đánh số phòng của từng nhà |
| Phòng có hợp đồng `PENDING` | Hiện “Chờ nhận phòng” | Tách “chờ cọc” và “đã cọc” cần hóa đơn cọc của P5 |
| `PATCH` | Trường không gửi thì giữ nguyên, gửi `null` thì xóa | Đặc tả không nói |
| Tiền có phần lẻ, ví dụ `2500000.5` | Từ chối | Tiền là số nguyên đồng. Mặc định của Jackson là lặng lẽ cắt phần lẻ |
| Giờ trong câu trả lời | Kèm `+07:00` | Giống ví dụ ở mục 7.8 |
| Nhà trọ đã lưu trữ | Nằm cuối danh sách, giao diện chỉ cho xem. Chưa mở lại được | FR-PROP-01 chỉ nói tới lưu trữ |
| Tài khoản ngân hàng ngừng dùng | Không chọn mới được. Nhà trọ đang dùng thì giữ tới khi chủ trọ đổi | Ngừng dùng không được làm mất nơi nhận tiền của hóa đơn sau |
| Nhật ký đổi giá | Ghi khi thêm, sửa, xóa giá, gắn với dịch vụ. Giá đầu tiên lúc tạo dịch vụ không ghi | Giá đầu tiên không phải là đổi giá. Gắn với dịch vụ thì xóa giá rồi vẫn tìm được |
| Cảnh báo BR-24 | Câu `warning` trong câu trả lời của giá, khi đơn giá lớn hơn ngưỡng | BR-24 viết “cao hơn” nên bằng ngưỡng thì chưa cảnh báo |
| Đồng ý lưu thông tin | Giao diện gửi có hoặc không, máy chủ ghi giờ và giữ mốc đầu tiên. Rút đồng ý khi còn số giấy tờ thì `CONSENT_REQUIRED` | Mốc giờ do máy chủ ghi mới dùng làm bằng chứng được. Giao diện báo trước rồi xóa số giấy tờ cùng lúc |
| Số giấy tờ | 8 đến 20 chữ và số, bốn ký tự cuối là số | Đủ cho CCCD, CMND cũ và hộ chiếu. Lược đồ chỉ nhận bốn chữ số cuối |
| Khóa webhook | 32 byte ngẫu nhiên viết dạng base64url. Chính chuỗi đó là khóa HMAC | Chủ trọ dán được vào SePay, không ai phải giải mã |
| Danh sách ngân hàng | File `banks.json` trong kho mã, 58 ngân hàng, lấy từ thư viện `vietnam-qr-pay` 1.6.0 (giấy phép MIT). Bỏ BIDC vì chưa dùng được, bỏ LienVietPostBank, Ocean Bank và DongA Bank vì là tên cũ | Đặc tả đòi danh sách có mã BIN mà không chỉ nguồn. Để sẵn trong kho thì không phụ thuộc mạng |
| Lệnh tạo dữ liệu mẫu | `scripts/seed-demo.mjs` tạo phần danh mục của phụ lục C qua API, chạy lại chỉ thêm phần còn thiếu. `SEED_PASSWORD` trống thì lệnh tự sinh và ghi vào `.env`. Hợp đồng, hóa đơn, giao dịch thêm dần theo giai đoạn | Đi qua API nên dữ liệu mẫu chịu đúng các kiểm tra như người dùng thật. Viết bằng Node vì kho mã đã cần Node, không phải thêm công cụ |
| Trang `/` của chủ trọ | Hướng dẫn ba bước đầu tiên | Bảng điều khiển thuộc P8 |

Việc phải nhớ ở giai đoạn sau:

- P4: lập hợp đồng phải khóa nhà trọ và phòng trước, rồi từ chối nhà đã lưu trữ và phòng bảo trì. Lưu trữ nhà trọ đã khóa dòng `properties`, nên hai việc không chen vào nhau.
- P5: khi tính hóa đơn phải khóa dòng giá, để giá không bị sửa giữa lúc tính và lúc phát hành. Giá chỉ nằm trong hóa đơn nháp thì được phép xóa, nên phải bỏ các dòng nháp dùng giá đó trước, nếu không khóa ngoại sẽ báo lỗi 500.

## Chờ chủ dự án quyết định

| Vấn đề | Cần quyết trước |
| --- | --- |
| Trigger `trg_lines_only_draft` ở phụ lục A chỉ xét hóa đơn đích. SQL trực tiếp vẫn chuyển được dòng từ hóa đơn đã phát hành sang bản nháp, và xóa được hóa đơn đã phát hành chưa có khoản trả. Đã thử trên PostgreSQL 17 và 19. Đề xuất: thêm migration V2 xét cả `OLD.invoice_id` và chặn `DELETE` hóa đơn khác `DRAFT` | P5 |
| FR-CONT-05 cho `move_out_date` từ `start_date`, phụ lục A đòi từ `billing_from`. Theo thứ tự ở mục 1.3 thì dùng `billing_from` | P4 |
| `forgot-password` không giới hạn số lần gọi. Từ khi email được gửi thật, người lạ có thể làm đầy hộp thư của người khác. Đề xuất: tối đa một email mỗi phút cho mỗi tài khoản | P8 |
| Phòng hoặc dịch vụ tạo nhầm chưa xóa được. Bảng `rooms` có cột `archived_at` nhưng không yêu cầu nào dùng tới. Hiện chỉ đổi được mã phòng và ngừng dùng dịch vụ | P4 |
| Câu nêu mục đích khi xin đồng ý (NFR-PRI-01) do tôi viết: “Thông tin chỉ dùng để lập hợp đồng, gửi hóa đơn và liên hệ trong thời gian thuê.” | Trước khi dùng thật |
