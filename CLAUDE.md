# QLPT

Hệ thống quản lý phòng trọ có đối soát chuyển khoản.
Đặc tả: docs/SRS.md, đọc mục 12 trước.

## Lệnh
- Chạy tất cả: docker compose up --build
- Backend: cd backend && ./mvnw verify
- Frontend: cd frontend && npm run lint && npm test && npm run build
- Webhook giả lập: scripts/send-webhook.sh PT12345678 2000000

## Luật bắt buộc
- Tiền là long (đồng). Số lượng và đơn giá là BigDecimal. Cấm float và double.
- Làm tròn HALF_UP một lần ở cuối mỗi dòng (BR-04).
- Mọi thao tác tiền khóa dòng contracts trước (BR-22) và nằm trong một giao dịch.
- Không tự hủy hợp đồng đã từng nhận tiền cọc (BR-26).
- Chống trùng bằng ràng buộc UNIQUE, không kiểm tra rồi mới ghi (BR-21).
- Không UPDATE, DELETE trên ledger_entries, audit_logs và dòng của hóa đơn đã phát hành. Không DELETE payments.
- Lọc theo owner_id ngay trong truy vấn. Tài nguyên của người khác trả 404.
- Không gọi mạng trong giao dịch cơ sở dữ liệu. Email đi qua bảng notifications.
- Không ghi log số giấy tờ, token, khóa bí mật, số dư tài khoản.
- Lấy giờ qua Clock. Múi giờ nghiệp vụ Asia/Ho_Chi_Minh.
- Không sửa migration đã chạy. Muốn đổi lược đồ phải hỏi trước.

## Quy ước
- Code, tên biến, commit bằng tiếng Anh. Giao diện và email bằng tiếng Việt.
- Commit theo Conventional Commits, kèm mã yêu cầu:
  feat(payment): allocate surplus to oldest invoice (BR-15)
- Tên test mở đầu bằng mã quy tắc: BR15_surplusGoesToOldestInvoice
- Quyết định ngoài đặc tả ghi vào docs/decisions.md
