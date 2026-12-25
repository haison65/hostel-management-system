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

## Chờ chủ dự án quyết định

| Vấn đề | Cần quyết trước |
| --- | --- |
| Trigger `trg_lines_only_draft` ở phụ lục A chỉ xét hóa đơn đích. SQL trực tiếp vẫn chuyển được dòng từ hóa đơn đã phát hành sang bản nháp, và xóa được hóa đơn đã phát hành chưa có khoản trả. Đã thử trên PostgreSQL 17 và 19. Đề xuất: thêm migration V2 xét cả `OLD.invoice_id` và chặn `DELETE` hóa đơn khác `DRAFT` | P5 |
| `notifications` không có `owner_id`. Email mời gửi lỗi không có đường nào lọc theo chủ trọ để hiện ra (FR-NOTI-01, FR-AUTH-04) | P1 |
| Email mời và đặt lại mật khẩu gửi sau, nên liên kết chứa token phải nằm trong `notifications.payload`, trong khi mục 6.2 yêu cầu chỉ lưu mã băm của token | P1 |
| FR-CONT-05 cho `move_out_date` từ `start_date`, phụ lục A đòi từ `billing_from`. Theo thứ tự ở mục 1.3 thì dùng `billing_from` | P4 |
