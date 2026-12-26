# QLPT

Hệ thống quản lý phòng trọ có đối soát chuyển khoản. Đặc tả nằm ở [docs/SRS.md](docs/SRS.md).

Đang ở giai đoạn P1: đăng ký, đăng nhập, lời mời người thuê, quên mật khẩu. Email mới chỉ được xếp hàng, tới P8 mới gửi thật.

## Chạy

Cần Docker, không cần cài thêm gì khác.

```sh
docker compose up --build
```

| Địa chỉ | Là gì |
| --- | --- |
| http://localhost:5173 | Giao diện |
| http://localhost:8080/swagger-ui.html | Tài liệu API |
| http://localhost:8080/actuator/health | Trạng thái máy chủ và cơ sở dữ liệu |
| http://localhost:8025 | Hộp thư thử (Mailpit) |

Không cần file `.env`: giá trị mặc định trong `docker-compose.yml` chỉ dành cho máy phát triển. Muốn đổi thì chép `.env.example` thành `.env`. Khi `JWT_SECRET` trống, máy chủ tự sinh khóa mới sau mỗi lần khởi động.

Xóa sạch dữ liệu để chạy lại từ đầu: `docker compose down -v`.

## Kiểm tra

```sh
cd backend && ./mvnw verify      # cần JDK 21 trở lên và Docker đang chạy (Testcontainers)
cd frontend && npm ci && npm run lint && npm test && npm run build
```

Sửa định dạng: `./mvnw spotless:apply` và `npm run format`.

## Tài liệu

- [Quyết định kỹ thuật ngoài đặc tả](docs/decisions.md)
- Giải thích từng giai đoạn: [P0](docs/walkthrough/P0.md), [P1](docs/walkthrough/P1.md)
