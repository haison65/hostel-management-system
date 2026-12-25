# Đặc tả yêu cầu phần mềm: Hệ thống quản lý phòng trọ (QLPT)

Dec 25, 2026 · @Lê Hải Sơn

## Tóm tắt

QLPT giúp chủ trọ chốt điện nước, phát hành hóa đơn và biết ngay phòng nào đã chuyển tiền mà không phải dò sao kê. Người thuê quét mã QR trên hóa đơn, SePay báo tiền về qua webhook, hệ thống tự gạch nợ đúng hóa đơn và cập nhật công nợ.

Trọng tâm kỹ thuật là tiền phải luôn khớp. Webhook gửi lặp, chuyển thiếu, chuyển thừa, sai nội dung hay hai khoản tiền đến cùng lúc đều không được làm sai công nợ.

**Cách dùng tài liệu.** Claude bắt đầu từ mục 12, làm lần lượt từng giai đoạn và đọc các mục được dẫn ở đó. Người cần hiểu nhanh thì xem mục 2 và mục 5.

### Quyết định đã chốt

| Mã | Quyết định | Vì sao |
| --- | --- | --- |
| QĐ-01 | Java 21, Spring Boot 4.2, PostgreSQL 17 trở lên, React và TypeScript | Kiểu dữ liệu chặt và quản lý giao dịch tốt, hợp với nghiệp vụ tiền |
| QĐ-02 | Một ứng dụng chia mô-đun, một kho mã | Mọi thao tác tiền nằm trong một giao dịch cơ sở dữ liệu, ít thành phần phải vận hành |
| QĐ-03 | Tiền phòng trả trước, điện nước trả sau | Giả định cho phiên bản 1, cần chủ trọ xác nhận (GĐ-01) |
| QĐ-04 | Đối soát bằng webhook SePay, xác thực HMAC-SHA256 | Dùng được tài khoản ngân hàng sẵn có và có chế độ thử |
| QĐ-05 | Hệ thống tự sinh mã VietQR | Không gửi số tài khoản và số tiền cho dịch vụ ảnh bên ngoài |
| QĐ-06 | Hai vai trò: chủ trọ và người thuê | Đủ cho nhà trọ nhỏ; vai trò nhân viên để phiên bản sau |
| QĐ-07 | Hóa đơn là phiếu báo tiền trọ, không phải hóa đơn thuế | Hóa đơn điện tử có quy định riêng, nằm ngoài phạm vi |
| QĐ-08 | Tiền là số nguyên đồng; ngày nghiệp vụ theo giờ Việt Nam | Tránh sai số thập phân và lệch ngày |
| QĐ-09 | Không sửa, không xóa dữ liệu tiền đã ghi; sai thì đảo bút toán | Luôn truy được ai đã làm gì |
| QĐ-10 | Thông báo chỉ qua email | Dễ thử, không cần đăng ký kênh nhắn tin |
| QĐ-11 | Chỉ tự hủy hợp đồng chưa từng nhận tiền; đã có tiền thì chủ trọ quyết định | Không để máy tự xử lý tiền cọc của khách |

**Mục lục**

- [Tóm tắt](#tóm-tắt)
  - [Quyết định đã chốt](#quyết-định-đã-chốt)
- [1. Giới thiệu](#1-giới-thiệu)
  - [1.1 Mục đích](#11-mục-đích)
  - [1.2 Phạm vi](#12-phạm-vi)
  - [1.3 Quy ước](#13-quy-ước)
  - [1.4 Thuật ngữ](#14-thuật-ngữ)
  - [1.5 Tài liệu tham chiếu](#15-tài-liệu-tham-chiếu)
  - [1.6 Lịch sử phiên bản](#16-lịch-sử-phiên-bản)
- [2. Mô tả tổng quan](#2-mô-tả-tổng-quan)
  - [2.1 Bối cảnh](#21-bối-cảnh)
  - [2.2 Người dùng và tác nhân](#22-người-dùng-và-tác-nhân)
  - [2.3 Công nghệ](#23-công-nghệ)
  - [2.4 Cấu trúc mã nguồn](#24-cấu-trúc-mã-nguồn)
  - [2.5 Ràng buộc](#25-ràng-buộc)
  - [2.6 Giả định cần chủ trọ xác nhận](#26-giả-định-cần-chủ-trọ-xác-nhận)
- [3. Yêu cầu chức năng](#3-yêu-cầu-chức-năng)
  - [3.1 Tài khoản và phân quyền (AUTH)](#31-tài-khoản-và-phân-quyền-auth)
  - [3.2 Nhà trọ, phòng, dịch vụ (PROP)](#32-nhà-trọ-phòng-dịch-vụ-prop)
  - [3.3 Người thuê và hợp đồng (CONT)](#33-người-thuê-và-hợp-đồng-cont)
  - [3.4 Chỉ số điện nước (METER)](#34-chỉ-số-điện-nước-meter)
  - [3.5 Hóa đơn (INV)](#35-hóa-đơn-inv)
  - [3.6 Thanh toán và đối soát (PAY)](#36-thanh-toán-và-đối-soát-pay)
  - [3.7 Thông báo (NOTI)](#37-thông-báo-noti)
  - [3.8 Báo cáo và nhật ký (RPT, AUD)](#38-báo-cáo-và-nhật-ký-rpt-aud)
- [4. Quy tắc nghiệp vụ](#4-quy-tắc-nghiệp-vụ)
  - [4.1 Kỳ, ngày ở và làm tròn](#41-kỳ-ngày-ở-và-làm-tròn)
  - [4.2 Điện, nước và dịch vụ](#42-điện-nước-và-dịch-vụ)
  - [4.3 Vòng đời hóa đơn](#43-vòng-đời-hóa-đơn)
  - [4.4 Tiền vào](#44-tiền-vào)
  - [4.5 Thanh lý](#45-thanh-lý)
  - [4.6 Chống trùng và khóa](#46-chống-trùng-và-khóa)
  - [4.7 Nhắc nợ, cảnh báo và báo cáo](#47-nhắc-nợ-cảnh-báo-và-báo-cáo)
  - [4.8 Ví dụ xuyên suốt](#48-ví-dụ-xuyên-suốt)
  - [4.9 Đặt cọc và giữ phòng](#49-đặt-cọc-và-giữ-phòng)
- [5. Use case chính](#5-use-case-chính)
  - [UC-01 Lập hợp đồng và nhận phòng](#uc-01-lập-hợp-đồng-và-nhận-phòng)
  - [UC-02 Chốt tháng](#uc-02-chốt-tháng)
  - [UC-03 Người thuê trả tiền bằng QR](#uc-03-người-thuê-trả-tiền-bằng-qr)
  - [UC-04 Xử lý giao dịch chưa khớp](#uc-04-xử-lý-giao-dịch-chưa-khớp)
  - [UC-05 Trả phòng và thanh lý](#uc-05-trả-phòng-và-thanh-lý)
- [6. Mô hình dữ liệu](#6-mô-hình-dữ-liệu)
  - [6.1 Sơ đồ quan hệ](#61-sơ-đồ-quan-hệ)
  - [6.2 Các bảng](#62-các-bảng)
  - [6.3 Trạng thái](#63-trạng-thái)
  - [6.4 Quy ước dữ liệu](#64-quy-ước-dữ-liệu)
  - [6.5 Việc chạy nền](#65-việc-chạy-nền)
- [7. Giao diện API](#7-giao-diện-api)
  - [7.1 Quy ước](#71-quy-ước)
  - [7.2 Tài khoản](#72-tài-khoản)
  - [7.3 Nhà trọ, phòng, dịch vụ (OWNER)](#73-nhà-trọ-phòng-dịch-vụ-owner)
  - [7.4 Người thuê và hợp đồng (OWNER)](#74-người-thuê-và-hợp-đồng-owner)
  - [7.5 Chỉ số và hóa đơn (OWNER)](#75-chỉ-số-và-hóa-đơn-owner)
  - [7.6 Thanh toán và đối soát](#76-thanh-toán-và-đối-soát)
  - [7.7 Báo cáo, nhật ký và trang người thuê](#77-báo-cáo-nhật-ký-và-trang-người-thuê)
  - [7.8 Ví dụ](#78-ví-dụ)
- [8. Tích hợp thanh toán](#8-tích-hợp-thanh-toán)
  - [8.1 Mã VietQR](#81-mã-vietqr)
  - [8.2 Webhook SePay](#82-webhook-sepay)
  - [8.3 Cấu hình SePay](#83-cấu-hình-sepay)
  - [8.4 Khi máy chủ lỗi hoặc ngừng](#84-khi-máy-chủ-lỗi-hoặc-ngừng)
  - [8.5 Cách thử](#85-cách-thử)
- [9. Giao diện người dùng](#9-giao-diện-người-dùng)
  - [9.1 Nguyên tắc](#91-nguyên-tắc)
  - [9.2 Danh sách màn hình](#92-danh-sách-màn-hình)
  - [9.3 Màn hình cần làm kỹ](#93-màn-hình-cần-làm-kỹ)
- [10. Yêu cầu phi chức năng](#10-yêu-cầu-phi-chức-năng)
- [11. Kiểm chứng và nghiệm thu](#11-kiểm-chứng-và-nghiệm-thu)
  - [11.1 Các tầng kiểm thử](#111-các-tầng-kiểm-thử)
  - [11.2 Ca nghiệm thu](#112-ca-nghiệm-thu)
  - [11.3 Truy vấn toàn vẹn](#113-truy-vấn-toàn-vẹn)
  - [11.4 Ma trận truy vết](#114-ma-trận-truy-vết)
- [12. Hướng dẫn thực hiện cho Claude](#12-hướng-dẫn-thực-hiện-cho-claude)
  - [12.1 Cách làm việc](#121-cách-làm-việc)
  - [12.2 Các giai đoạn](#122-các-giai-đoạn)
  - [12.3 Nội dung CLAUDE.md](#123-nội-dung-claudemd)
  - [12.4 Câu lệnh mở đầu](#124-câu-lệnh-mở-đầu)
- [Phụ lục A. Lược đồ cơ sở dữ liệu](#phụ-lục-a-lược-đồ-cơ-sở-dữ-liệu)
- [Phụ lục B. Mã lỗi](#phụ-lục-b-mã-lỗi)
- [Phụ lục C. Dữ liệu mẫu](#phụ-lục-c-dữ-liệu-mẫu)
- [Phụ lục D. Biến môi trường](#phụ-lục-d-biến-môi-trường)
- [Phụ lục E. Biểu giá điện sinh hoạt](#phụ-lục-e-biểu-giá-điện-sinh-hoạt)
- [Phụ lục F. Email](#phụ-lục-f-email)

## 1. Giới thiệu

### 1.1 Mục đích

Đây là căn cứ duy nhất để thiết kế, lập trình và nghiệm thu QLPT phiên bản 1. Người đọc gồm chủ dự án, người lập trình (kể cả Claude) và người kiểm thử. Bố cục theo khung SRS của ISO/IEC/IEEE 29148:2018.

### 1.2 Phạm vi

| Trong phiên bản 1 | Không làm ở phiên bản 1 |
| --- | --- |
| Nhà trọ, phòng, dịch vụ, lịch sử đơn giá | Hóa đơn điện tử, kê khai thuế |
| Hợp đồng từ lúc đặt cọc đến lúc thanh lý | Ký hợp đồng bằng chữ ký số |
| Chốt chỉ số điện nước, kể cả khi thay đồng hồ | Đọc chỉ số tự động từ đồng hồ hoặc ảnh chụp |
| Hóa đơn tháng, hóa đơn cọc, hóa đơn thanh lý | Đăng tin và đặt phòng trực tuyến |
| Mã VietQR, đối soát chuyển khoản, ghi thu tiền mặt | Thẻ, ví điện tử, tự động chuyển tiền hoàn cho người thuê |
| Nhắc nợ qua email, báo cáo, nhật ký thay đổi | Zalo, SMS, ứng dụng di động riêng |
| Trang cho người thuê xem và trả hóa đơn | Vai trò nhân viên, nhiều chủ chung một nhà trọ, đăng ký tạm trú |

### 1.3 Quy ước

- **PHẢI** là bắt buộc để nghiệm thu, **NÊN** là được phép bỏ khi có lý do ghi lại, **CÓ THỂ** là tùy chọn.
- Mức ưu tiên: **M** bắt buộc, **S** nên có, **C** có thì tốt.
- Mã định danh: `FR` yêu cầu chức năng, `BR` quy tắc nghiệp vụ, `NFR` yêu cầu phi chức năng, `UC` use case, `AT` ca nghiệm thu, `QĐ` quyết định, `GĐ` giả định.
- Tên trong code viết bằng tiếng Anh và đặt trong `dấu này`. Giao diện và email viết bằng tiếng Việt.
- Khi hai chỗ mâu thuẫn, ưu tiên theo thứ tự: quy tắc nghiệp vụ (mục 4), lược đồ dữ liệu (phụ lục A), yêu cầu chức năng (mục 3), API (mục 7), giao diện (mục 9).

### 1.4 Thuật ngữ

| Thuật ngữ | Tên trong code | Nghĩa |
| --- | --- | --- |
| Kỳ hóa đơn | `period` | Tháng dương lịch, dạng `2027-03` |
| Ngày chốt | `billing_day` | Ngày trong tháng mà chủ trọ ghi chỉ số và lập hóa đơn, từ 1 đến 28 |
| Hóa đơn tháng | `MONTHLY` | Tiền phòng, dịch vụ và điện nước của một kỳ |
| Hóa đơn cọc | `DEPOSIT` | Khoản đặt cọc khi lập hợp đồng, không tính vào doanh thu |
| Hóa đơn thanh lý | `SETTLEMENT` | Điện nước đợt cuối và phí phát sinh khi trả phòng |
| Mã thanh toán | `payment_code` | Chuỗi `PT` kèm 8 chữ số, nằm trong nội dung chuyển khoản |
| Khớp giao dịch | `match` | Gắn một khoản tiền vào với hợp đồng và hóa đơn |
| Phân bổ | `allocation` | Chia một khoản tiền vào một hay nhiều hóa đơn |
| Tiền thừa | `CREDIT` | Tiền người thuê trả dư, tự trừ vào hóa đơn sau |
| Cọc đang giữ | `DEPOSIT` (sổ) | Số tiền cọc chủ trọ còn giữ của hợp đồng, gồm cả khoản đền chưa trả |
| Tiền giữ chỗ | `holding_amount` | Phần tiền cọc phải nhận được thì phòng mới được giữ |
| Hạn giữ phòng | `hold_until` | Thời điểm cuối cùng để nhận tiền giữ chỗ |
| Đảo bút toán | `reverse` | Vô hiệu một lần ghi tiền sai, giữ nguyên dấu vết |

### 1.5 Tài liệu tham chiếu

- [ISO/IEC/IEEE 29148:2018](https://www.iso.org/standard/72089.html), kỹ nghệ yêu cầu; bản này kế tục IEEE 830-1998.
- SePay: [tích hợp webhook](https://developer.sepay.vn/en/sepay-webhooks/tich-hop-webhook), [xác thực](https://developer.sepay.vn/en/sepay-webhooks/xac-thuc), [gửi lại khi lỗi](https://developer.sepay.vn/en/sepay-webhooks/xu-ly-loi), [mã thanh toán](https://developer.sepay.vn/en/sepay-webhooks/cau-hinh-ma-thanh-toan), [chế độ thử](https://developer.sepay.vn/en/sepay-webhooks/test-mode/so-sanh-voi-live).
- Giá điện cho người thuê nhà: [Thông tư 60/2025/TT-BCT và Nghị định 133/2026/NĐ-CP](https://thuvienphapluat.vn/hoi-dap-phap-luat/quy-dinh-ve-thu-tien-dien-nha-tro-2026-nhu-the-nao-138089756.html), [biểu giá theo Quyết định 2892/QĐ-BCT](https://baovanhoa.vn/gia-dien-giam-nguoi-thue-tro-co-duoc-giam-tien-dien.html).
- [Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15](https://thuvienphapluat.vn/van-ban/Bo-may-hanh-chinh/Luat-Bao-ve-du-lieu-ca-nhan-2025-so-91-2025-QH15-625628.aspx), hiệu lực từ 01/01/2026.
- [Yêu cầu hệ thống của Spring Boot 4.2](https://docs.spring.io/spring-boot/4.2/system-requirements.html).
- Đặt cọc: [Điều 328 Bộ luật Dân sự 2015](https://thuvienphapluat.vn/phap-luat/muc-dich-cua-tien-dat-coc-thue-tro-la-gi-tien-dat-coc-thue-tro-co-lay-lai-duoc-khong-co-can-lap-hop-86023-174322.html); [Nghị quyết 03/2026/NQ-HĐTP](https://tapchitoaan.vn/index.php/nghi-quyet-cua-hoi-dong-tham-phan-tandtc-huong-dan-ap-dung-phap-luat-trong-giai-quyet-tranh-chap-ve-dat-coc16557.html), hiệu lực từ 15/10/2026.

### 1.6 Lịch sử phiên bản

| Phiên bản | Ngày | Nội dung |
| --- | --- | --- |
| 1.0 | 25/12/2026 | Bản đầu tiên |
| 1.1 | 25/12/2026 | Thêm mục 4.9 về đặt cọc: giữ phòng có thời hạn, tiền giữ chỗ, mất cọc, đền cọc (FR-CONT-08, BR-26, BR-27, AT-36 đến AT-43) |

## 2. Mô tả tổng quan

### 2.1 Bối cảnh

QLPT là ứng dụng web độc lập gồm giao diện React, máy chủ Spring Boot và cơ sở dữ liệu PostgreSQL. Hệ thống làm việc với hai bên ngoài: SePay gửi webhook khi tài khoản ngân hàng có tiền vào, máy chủ SMTP chuyển email.

*Diagram: SePay báo tiền về thẳng mô-đun payment, không ai phải dò sao kê (Kiến trúc QLPT và các bên ngoài)*

+ Chủ trọ
+ Người thuê
+ Ngân hàng
+ Giao diện React · trang quản lý cho chủ trọ, trang hóa đơn cho người thuê
+ SePay · báo biến động số dư
+ Máy chủ Spring Boot · việc nền: tạo bản nháp, nhắc nợ, gửi email
  + auth · tài khoản
  + property · phòng, đơn giá
  + contract · hợp đồng, thanh lý
  + metering · chỉ số
  + billing · hóa đơn
  + payment (highlighted) · QR, đối soát, sổ tiền
  + audit · nhật ký
  + report · báo cáo
  + notification · hàng đợi email
+ Máy chủ SMTP · gửi email
+ PostgreSQL · 20 bảng, chống trùng bằng ràng buộc UNIQUE
+ Chủ trọ → Giao diện React
+ Người thuê → Giao diện React
+ Người thuê → Ngân hàng: quét QR, chuyển tiền
+ Ngân hàng → SePay
+ Giao diện React → Máy chủ Spring Boot: REST, JSON
+ Máy chủ Spring Boot → PostgreSQL: mỗi thao tác tiền là một giao dịch
+ notification → Máy chủ SMTP
+ SePay → payment: webhook có chữ ký (highlighted)

### 2.2 Người dùng và tác nhân

| Tác nhân | Mã | Đặc điểm | Việc chính |
| --- | --- | --- | --- |
| Chủ trọ | `OWNER` | Quen sổ tay hoặc Excel, thao tác nhiều trên điện thoại | Chốt chỉ số, phát hành hóa đơn, xử lý giao dịch chưa khớp, thanh lý hợp đồng |
| Người thuê | `TENANT` | Mở hóa đơn từ email trên điện thoại, có thể không tạo tài khoản | Xem hóa đơn, quét QR để trả, xem lịch sử |
| Bộ lập lịch | `SYSTEM` | Tiến trình nền trong máy chủ | Tạo hóa đơn nháp, hủy hợp đồng hết hạn giữ phòng, nhắc nợ, gửi email |
| SePay | `SEPAY` | Dịch vụ bên ngoài | Báo tiền vào qua webhook |

### 2.3 Công nghệ

| Thành phần | Lựa chọn |
| --- | --- |
| Máy chủ | Java 21, [Spring Boot 4.2.x](https://docs.spring.io/spring-boot/4.2/system-requirements.html), Maven, Spring MVC, Spring Security, Bean Validation |
| Dữ liệu | PostgreSQL 17 trở lên, Spring Data JPA, SQL thuần cho báo cáo, Flyway quản lý phiên bản lược đồ |
| Giao diện | React 19, TypeScript chế độ strict, Vite, React Router, TanStack Query, React Hook Form, Zod, Tailwind CSS |
| Tài liệu API | springdoc-openapi sinh OpenAPI từ code |
| Mã QR | ZXing ở máy chủ (ảnh PNG cho email), thư viện `qrcode` ở giao diện |
| Kiểm thử | JUnit và AssertJ đi kèm Spring Boot, Testcontainers với PostgreSQL thật, Playwright cho luồng đầu cuối |
| Đóng gói | Docker, Docker Compose, GitHub Actions; Mailpit nhận email khi phát triển |

Nếu một thư viện chưa chạy được với Spring Boot 4.2 thì lùi về 4.1.x và ghi lý do vào README. Thư viện ngoài bảng này chỉ thêm khi có lý do ghi lại.

### 2.4 Cấu trúc mã nguồn

```text
qlpt/
├── CLAUDE.md                 quy ước làm việc (mục 12.3)
├── README.md                 cách chạy, quyết định kỹ thuật
├── docs/SRS.md               bản xuất Markdown của tài liệu này
├── docker-compose.yml        postgres, mailpit, backend, frontend
├── scripts/send-webhook.sh   ký và gửi webhook giả lập vào máy chủ cục bộ
├── backend/
│   ├── src/main/java/vn/qlpt/
│   │   ├── auth/             FR-AUTH
│   │   ├── property/         FR-PROP: nhà trọ, phòng, dịch vụ, đơn giá, tài khoản ngân hàng
│   │   ├── contract/         FR-CONT: người thuê, hợp đồng, thanh lý
│   │   ├── metering/         FR-METER
│   │   ├── billing/          FR-INV
│   │   │   └── calc/         hàm tính tiền thuần Java, không phụ thuộc Spring hay JPA
│   │   ├── payment/          FR-PAY: QR, webhook, phân bổ, sổ tiền
│   │   ├── notification/     FR-NOTI
│   │   ├── report/           FR-RPT
│   │   ├── audit/            FR-AUD
│   │   └── shared/           lỗi, tiền, thời gian, mã hóa, phân trang
│   └── src/main/resources/db/migration/V1__init.sql   (phụ lục A)
└── frontend/
    └── src/{app,features,components,lib}
```

Mô-đun chỉ gọi nhau qua lớp service công khai, không đọc thẳng bảng của mô-đun khác. Riêng `report` được đọc mọi bảng.

### 2.5 Ràng buộc

- **Giá điện.** Tổng tiền điện chủ nhà thu của người thuê không được vượt hóa đơn hằng tháng của điện lực; thu cao hơn quy định bị phạt 20 đến 30 triệu đồng và phải trả lại phần thu thừa ([Thông tư 60/2025/TT-BCT, Nghị định 133/2026/NĐ-CP](https://thuvienphapluat.vn/hoi-dap-phap-luat/quy-dinh-ve-thu-tien-dien-nha-tro-2026-nhu-the-nao-138089756.html)). Hệ thống đáp ứng bằng BR-08, BR-24 và FR-RPT-03.
- **Dữ liệu cá nhân.** Hệ thống lưu thông tin người thuê nên phải theo Luật 91/2025/QH15. Yêu cầu cụ thể nằm ở nhóm NFR-PRI.
- **Webhook.** SePay chỉ gọi địa chỉ công khai, không gọi localhost hay IP nội bộ. Một lần gửi được tính là thành công khi máy chủ trả HTTP 200 hoặc 201 với thân `{"success": true}` trong 30 giây.
- **Không phải hóa đơn thuế.** Mọi hóa đơn hiển thị, in hoặc gửi email PHẢI ghi dòng “Phiếu báo tiền trọ, không thay thế hóa đơn điện tử”.
- **Đặt cọc.** Khách từ chối thuê thì mất cọc. Chủ trọ từ chối cho thuê thì trả lại cọc và thêm một khoản tương đương, trừ khi hai bên có thỏa thuận khác ([Điều 328 Bộ luật Dân sự 2015](https://thuvienphapluat.vn/phap-luat/muc-dich-cua-tien-dat-coc-thue-tro-la-gi-tien-dat-coc-thue-tro-co-lay-lai-duoc-khong-co-can-lap-hop-86023-174322.html)). Hai bên cùng có lỗi hoặc gặp việc bất khả kháng thì không phạt cọc ([Nghị quyết 03/2026/NQ-HĐTP](https://tapchitoaan.vn/index.php/nghi-quyet-cua-hoi-dong-tham-phan-tandtc-huong-dan-ap-dung-phap-luat-trong-giai-quyet-tranh-chap-ve-dat-coc16557.html)). Hệ thống đáp ứng bằng BR-27.

### 2.6 Giả định cần chủ trọ xác nhận

| Mã | Giả định của phiên bản 1 | Nếu thực tế khác thì sửa |
| --- | --- | --- |
| GĐ-01 | Hóa đơn tháng P thu tiền phòng của tháng P (trả trước) và điện nước đã dùng đến ngày chốt (trả sau) | BR-01, BR-03 |
| GĐ-02 | Mỗi phòng có đồng hồ điện riêng; nước theo đồng hồ hoặc theo người | FR-PROP-03 |
| GĐ-03 | Trả phòng giữa tháng thì mặc định không hoàn tiền phòng những ngày không ở | BR-20 |
| GĐ-04 | Chủ trọ có tài khoản ngân hàng được SePay hỗ trợ và đồng ý liên kết | Không liên kết thì vẫn dùng được, ghi thu tay theo FR-PAY-05 |
| GĐ-05 | Mỗi phòng có một người đại diện ký hợp đồng, hệ thống chỉ lưu số người ở | FR-CONT-02 |
| GĐ-06 | Phần lớn người thuê có email | FR-NOTI-01 |
| GĐ-07 | Chưa nhận tiền thì phòng được giữ 48 giờ, quá hạn thì tự hủy | `hold_hours` của nhà trọ, BR-26 |
| GĐ-08 | Bên nào dừng hợp đồng thì bên đó chịu: khách mất cọc, chủ trọ hoàn cọc và đền thêm bằng số cọc. Chưa xét số ngày báo trước | BR-27, FR-CONT-06, FR-CONT-07 |

## 3. Yêu cầu chức năng

Phiên bản 1 có 41 yêu cầu: 35 bắt buộc (M), 5 nên có (S) và 1 tùy chọn (C). Mỗi gạch đầu dòng là một điều hệ thống PHẢI làm, trừ khi ghi khác. Cách kiểm nằm ở mục 11.

### 3.1 Tài khoản và phân quyền (AUTH)

#### FR-AUTH-01 Đăng ký chủ trọ (M)

- Nhập họ tên, email và mật khẩu từ 10 ký tự trở lên.
- Email duy nhất, không phân biệt hoa thường. Trùng thì trả `EMAIL_TAKEN`.
- Phiên bản 1 không xác minh email khi đăng ký.

#### FR-AUTH-02 Đăng nhập và giữ phiên (M)

- Access token (JWT) sống 15 phút. Refresh token sống 30 ngày và nằm trong cookie `HttpOnly`.
- Mỗi refresh token chỉ dùng một lần. Token đã dùng mà xuất hiện lại thì thu hồi cả chuỗi `family_id`.
- Sai 5 lần trong 15 phút theo cặp email và IP thì chặn 15 phút, trả `TOO_MANY_ATTEMPTS`.
- Đăng xuất thu hồi chuỗi token đang dùng.

#### FR-AUTH-03 Mời người thuê (M)

- Chủ trọ gửi lời mời từ hồ sơ người thuê đã có email. Liên kết dùng một lần, hết hạn sau 72 giờ; gửi lại thì liên kết cũ mất hiệu lực.
- Người nhận đặt mật khẩu để tạo tài khoản `TENANT`. Email đã có tài khoản `TENANT` thì đăng nhập để liên kết thêm hồ sơ, không tạo tài khoản mới.
- Email đang thuộc tài khoản `OWNER` thì trả `EMAIL_TAKEN`.

#### FR-AUTH-04 Phân quyền và cô lập dữ liệu (M)

- Chủ trọ chỉ thấy dữ liệu có `owner_id` của mình. Người thuê chỉ thấy hợp đồng và hóa đơn của mình.
- Truy cập tài nguyên của người khác trả 404, không trả 403, để không lộ việc tài nguyên có tồn tại.
- Điều kiện lọc nằm trong câu truy vấn, không đọc dữ liệu ra rồi mới lọc.

#### FR-AUTH-05 Quên mật khẩu (S)

- Gửi liên kết đặt lại qua email, dùng một lần, hết hạn sau 30 phút.
- Phản hồi giống nhau dù email có tồn tại hay không.
- Đặt lại xong thì thu hồi mọi phiên đang mở.

### 3.2 Nhà trọ, phòng, dịch vụ (PROP)

#### FR-PROP-01 Quản lý nhà trọ (M)

- Tạo và sửa tên, địa chỉ, ngày chốt (1 đến 28), số ngày tới hạn (1 đến 30), số giờ giữ phòng khi chờ cọc (1 đến 720, mặc định 48) và tài khoản nhận tiền.
- Nhà trọ không bị xóa mà được lưu trữ (`archived_at`). Còn hợp đồng `PENDING` hoặc `ACTIVE` thì không lưu trữ được, trả `HAS_OPEN_CONTRACT`.

#### FR-PROP-02 Quản lý phòng (M)

- Mã phòng duy nhất trong một nhà trọ. NÊN cho tạo nhanh một dãy phòng cùng giá, ví dụ P101 đến P110.
- Trạng thái phòng được suy ra khi đọc, không lưu: đang ở khi có hợp đồng `ACTIVE`, chờ cọc hoặc đã cọc khi có hợp đồng `PENDING` (BR-26), bảo trì khi `maintenance = true`, còn lại là trống.
- Phòng đang bảo trì không lập được hợp đồng, trả `ROOM_IN_MAINTENANCE`.

#### FR-PROP-03 Dịch vụ và lịch sử đơn giá (M)

- Có ba cách tính: `METERED` theo đồng hồ, `FIXED` theo số lượng cố định, `PER_PERSON` theo số người ở. Điện luôn là `METERED`.
- Đổi giá là thêm một dòng giá với ngày hiệu lực mới. Dòng giá đã dùng trong hóa đơn không phải nháp thì không sửa, không xóa, trả `PRICE_IN_USE`.
- Dịch vụ đã dùng chỉ được ngừng dùng (`active = false`), không xóa.

#### FR-PROP-04 Giá điện bậc thang (S)

- Dịch vụ điện chọn một trong hai kiểu: một giá (`FLAT`, BR-07) hoặc bậc thang theo số người (`TIERED`, BR-08).
- Màn hình nhập điền sẵn biểu giá ở phụ lục E để chủ trọ kiểm tra và sửa.
- Đơn giá một giá cao hơn ngưỡng thì cảnh báo theo BR-24.

#### FR-PROP-05 Kết nối tài khoản ngân hàng (M)

- Chọn ngân hàng từ danh sách có mã BIN, nhập số tài khoản và tên chủ tài khoản.
- Hệ thống sinh khóa bí mật webhook (32 byte ngẫu nhiên) và địa chỉ webhook riêng cho từng tài khoản. Khóa chỉ hiện một lần, lưu dạng mã hóa và tạo lại được.
- Màn hình hiện các bước cấu hình SePay (mục 8.3) và thời điểm nhận webhook gần nhất.

### 3.3 Người thuê và hợp đồng (CONT)

#### FR-CONT-01 Hồ sơ người thuê (M)

- Họ tên bắt buộc. Điện thoại, email và số giấy tờ tùy thân không bắt buộc.
- Số giấy tờ được mã hóa khi lưu, giao diện chỉ hiện 4 số cuối.
- Ghi thời điểm người thuê đồng ý cho lưu thông tin (`consent_at`). Thiếu mốc này thì không cho nhập số giấy tờ, trả `CONSENT_REQUIRED`.
- Cho ẩn danh hồ sơ khi không còn hợp đồng `PENDING` hoặc `ACTIVE`, không còn nợ và không còn tiền cần hoàn. Ẩn danh xóa tên, điện thoại, email, số giấy tờ và giữ lại hóa đơn.

#### FR-CONT-02 Lập hợp đồng (M)

- Nhập phòng, người đại diện, số người ở, ngày bắt đầu, ngày hết hạn (nếu có), tiền phòng, tiền cọc và các dịch vụ kèm số lượng. Hợp đồng mới ở trạng thái `PENDING`.
- Số người ở không vượt `max_occupants` của phòng.
- Phòng đang có hợp đồng `ACTIVE` chỉ nhận hợp đồng mới khi hợp đồng cũ đã có ngày trả phòng và ngày bắt đầu mới nằm sau ngày đó, nếu không trả `ROOM_OCCUPIED`. Mỗi phòng có tối đa một hợp đồng `PENDING`, trùng thì trả `ROOM_RESERVED`.
- Tiền cọc lớn hơn 0 thì nhập thêm tiền giữ chỗ và hạn giữ phòng, điền sẵn giá trị mặc định ở BR-26. Hệ thống tạo và phát hành ngay hóa đơn cọc.
- Hợp đồng có ngày hết hạn thì chọn được điều khoản mất cọc khi trả phòng trước hạn (`forfeit_on_early_exit`, mặc định tắt). Điều khoản này không sửa được sau khi lập hợp đồng.

#### FR-CONT-03 Nhận phòng (M)

- Nhập ngày nhận phòng thực tế (không ở tương lai) và chỉ số đầu cho mọi dịch vụ `METERED` của hợp đồng. Chỉ số đầu được ghi với ngày `billing_from`. Ngày nhận phòng thay cho `start_date`.
- Hệ thống tính tiền từ `billing_from`, mặc định bằng ngày nhận phòng. Hợp đồng đã chạy từ trước khi dùng hệ thống thì nhập một ngày muộn hơn để không tính lại các tháng cũ.
- Hóa đơn cọc chưa `PAID` thì trả `DEPOSIT_NOT_PAID`, trừ khi tiền cọc bằng 0. Phòng còn hợp đồng `ACTIVE` khác thì trả `ROOM_OCCUPIED`.
- Hợp đồng chuyển sang `ACTIVE`. Kỳ nào đã tới ngày chốt thì hệ thống tạo ngay hóa đơn nháp theo FR-INV-01.

#### FR-CONT-04 Thay đổi khi đang thuê (M)

- Sửa được số người ở, tiền phòng, ngày hết hạn, danh sách dịch vụ và số lượng.
- Thay đổi chỉ tác động lên hóa đơn lập hoặc tính lại sau đó. Hóa đơn đã phát hành giữ nguyên.
- Thêm dịch vụ `METERED` thì phải nhập chỉ số đầu. Chỉ bỏ được dịch vụ `METERED` khi chỉ số mới nhất đã nằm trong hóa đơn phát hành.
- Quá `end_date` mà chưa thanh lý thì hợp đồng vẫn `ACTIVE` và vẫn tính tiền; bảng điều khiển nhắc gia hạn hoặc thanh lý.

#### FR-CONT-05 Báo trả phòng (M)

- Ghi `move_out_date`, không sớm hơn `start_date` và không sớm hơn lần chốt chỉ số gần nhất. Sửa hoặc xóa được khi chưa thanh lý.
- Hóa đơn tháng lập sau đó tính tiền phòng đến hết ngày trả phòng (BR-03).

#### FR-CONT-06 Thanh lý hợp đồng (M)

- Nhập chỉ số cuối, phí phát sinh (nếu có) và chọn có hoàn tiền phòng những ngày không ở hay không. Chỉ số cuối được ghi với ngày trả phòng.
- Trả phòng trước `end_date` thì chọn thêm cách xử lý tiền cọc theo BR-27, mặc định là `REFUND`.
- Bản xem trước hiện từng bước của BR-20: các khoản còn nợ, tiền thừa, tiền cọc, khoản mất cọc hoặc đền cọc, số phải hoàn hoặc còn phải thu.
- Bước xác nhận chạy trong một giao dịch cơ sở dữ liệu. Số liệu đã khác bản xem trước, ví dụ vừa có tiền vào, thì dừng và trả `SETTLEMENT_CHANGED` kèm bản mới.
- Xong thì hợp đồng `ENDED` và phòng trống trở lại.

#### FR-CONT-07 Hủy hợp đồng chưa nhận phòng (M)

- Chỉ áp dụng cho hợp đồng `PENDING`. Hóa đơn cọc chưa có tiền thì chuyển `VOID`.
- Chủ trọ chọn lý do: khách đổi ý (`TENANT_WITHDREW`), chủ trọ đổi ý (`OWNER_WITHDREW`) hoặc hai bên thống nhất (`MUTUAL`).
- Đã nhận tiền cọc thì phải chọn cách xử lý theo BR-27, thiếu thì trả `DEPOSIT_HANDLING_REQUIRED`. Màn hình chọn sẵn `FORFEIT` khi khách đổi ý, `COMPENSATE` khi chủ trọ đổi ý và `REFUND` khi hai bên thống nhất.
- Yêu cầu gửi kèm số cọc đang giữ mà chủ trọ đang xem (`expectedDeposit`). Số thực tế đã khác, ví dụ khách vừa chuyển thêm, thì dừng và trả `DEPOSIT_CHANGED`.
- Số phải trả lại cho khách gồm tiền cọc, khoản đền và tiền thừa nếu có, chờ ghi nhận hoàn theo FR-PAY-08.

#### FR-CONT-08 Giữ phòng có thời hạn (M)

- Hợp đồng có tiền cọc giữ phòng đến `hold_until`. Chủ trọ đổi hoặc bỏ hạn được khi hợp đồng còn `PENDING`; mốc mới phải ở tương lai. Hạn trả đủ của hóa đơn cọc không đổi theo.
- Quá hạn mà chưa từng nhận tiền thì hệ thống tự hủy và phòng trống trở lại. Các trường hợp khác để chủ trọ quyết định (BR-26).
- Danh sách hợp đồng lọc được các hợp đồng cần chủ trọ quyết định. Bảng điều khiển (FR-RPT-01) dùng lại bộ lọc này.
- Email và trang hóa đơn cọc ghi rõ tiền giữ chỗ, hạn giữ phòng, hạn trả đủ tiền cọc và tiền cọc sẽ ra sao nếu mỗi bên đổi ý.

### 3.4 Chỉ số điện nước (METER)

#### FR-METER-01 Nhập chỉ số theo kỳ (M)

- Một bảng cho cả nhà trọ: mỗi dòng một phòng, mỗi cột một dịch vụ `METERED`. Bảng hiện chỉ số trước, ô nhập chỉ số mới và sản lượng tính ngay.
- Chỉ liệt kê hợp đồng `ACTIVE` đã có chỉ số đầu trước ngày chốt của kỳ.
- Ngày ghi phải sau ngày ghi của chỉ số trước và không ở tương lai. Lưu được từng phần. Dòng lỗi không chặn dòng khác; máy chủ trả kết quả theo từng dòng.
- Chỉ số mới nhỏ hơn chỉ số trước thì trả `READING_LOWER_THAN_PREVIOUS` và gợi ý thay đồng hồ.
- Chỉ số đã nằm trong hóa đơn phát hành, hoặc đã có chỉ số mới hơn, thì không sửa được, trả `READING_LOCKED`.
- Lưu xong thì hóa đơn nháp của kỳ đó tự tính lại.

#### FR-METER-02 Thay đồng hồ (M)

- Nhập số cuối của đồng hồ cũ và số đầu của đồng hồ mới. Sản lượng tính theo BR-05.
- Mỗi kỳ, mỗi dịch vụ của một phòng thay đồng hồ tối đa một lần.

#### FR-METER-03 Cảnh báo bất thường (S)

- Sản lượng bằng 0 hoặc lớn hơn 2 lần trung bình 3 kỳ gần nhất thì hiện cảnh báo cạnh ô nhập, vẫn cho lưu.

### 3.5 Hóa đơn (INV)

#### FR-INV-01 Tạo hóa đơn nháp hằng tháng (M)

- Mỗi ngày lúc 00:10, với mỗi hợp đồng `ACTIVE`, hệ thống tạo hóa đơn nháp cho mọi kỳ từ tháng của `billing_from` đến tháng hiện tại mà ngày chốt đã tới và chưa có hóa đơn tháng còn hiệu lực. Máy chủ nghỉ vài ngày thì lần chạy sau tự làm bù.
- Nút “Tạo hóa đơn kỳ này” gọi cùng một hàm. Chạy lại bao nhiêu lần cũng không tạo trùng.
- Bản nháp chưa đủ chỉ số hiện nhãn “Thiếu chỉ số”.
- Muốn miễn tiền một kỳ thì thêm dòng `ADJUSTMENT` để tổng bằng 0 rồi phát hành. Chỉ xóa bản nháp thì hôm sau hệ thống tạo lại.

#### FR-INV-02 Xem và điều chỉnh bản nháp (M)

- Thêm hoặc xóa dòng `ADJUSTMENT` với số tiền âm hoặc dương, bắt buộc có mô tả.
- “Tính lại” dựng lại các dòng do hệ thống tạo và giữ nguyên dòng `ADJUSTMENT`.
- Xóa được bản nháp. Hóa đơn đã phát hành thì không xóa được.

#### FR-INV-03 Phát hành (M)

- Phát hành một hoặc nhiều hóa đơn cùng lúc. Mỗi hóa đơn là một giao dịch riêng; kết quả trả theo từng hóa đơn.
- Điều kiện và các bước theo BR-10. Phát hành xong thì có hạn trả, mã thanh toán, đã tự trừ tiền thừa và đã xếp email vào hàng đợi.

#### FR-INV-04 Hủy và lập lại (M)

- Hủy hóa đơn đã phát hành theo BR-12, bắt buộc có lý do. Sau đó tạo được bản nháp mới cho cùng kỳ.

#### FR-INV-05 Người thuê xem hóa đơn (M)

- Xem danh sách và chi tiết từng dòng, các khoản đã trả, số còn lại và số tiền thừa đang có.
- Không thấy bản nháp. Hóa đơn đã hủy hiện “Đã hủy” và không có QR.

#### FR-INV-06 Xuất PDF (C)

- Xuất một hóa đơn ra PDF khổ A5, có QR và đủ dấu tiếng Việt.

### 3.6 Thanh toán và đối soát (PAY)

#### FR-PAY-01 Mã QR (M)

- QR chứa số tiền còn phải trả tại thời điểm xem và mã thanh toán, dựng theo mục 8.1.
- Hóa đơn cọc chưa đủ tiền giữ chỗ thì QR mang phần tiền giữ chỗ còn thiếu, người thuê đổi được sang QR trả đủ tiền cọc. Hai QR dùng chung một mã thanh toán.
- Bên cạnh QR có ngân hàng, số tài khoản, tên chủ tài khoản, số tiền, nội dung và nút sao chép từng mục.
- Trang hóa đơn đang mở hỏi lại trạng thái mỗi 5 giây, dừng khi `PAID` hoặc sau 15 phút.
- Nhà trọ chưa có tài khoản ngân hàng, hoặc hợp đồng đã `CANCELLED`, thì hóa đơn không có QR.

#### FR-PAY-02 Nhận webhook SePay (M)

- Xác thực, chống trùng, lưu giao dịch và trả lời đúng định dạng theo mục 8.2.

#### FR-PAY-03 Tự động khớp và phân bổ (M)

- Tìm hóa đơn theo BR-14 và phân bổ tiền theo BR-15.

#### FR-PAY-04 Xử lý giao dịch chưa khớp (M)

- Chủ trọ thấy danh sách giao dịch `UNMATCHED` gồm số tiền, nội dung và thời gian; gán vào một hóa đơn hoặc bỏ qua kèm lý do.
- Giao dịch đã bỏ qua khôi phục được về `UNMATCHED`.
- NÊN gợi ý các hóa đơn có số còn lại đúng bằng số tiền giao dịch.

#### FR-PAY-05 Ghi nhận thu tay (M)

- Ghi tiền mặt (`CASH`) hoặc chuyển khoản ngoài hệ thống (`MANUAL_TRANSFER`) cho một hóa đơn. Số tiền không vượt số còn lại, nếu không trả `AMOUNT_EXCEEDS_REMAINING`.
- Yêu cầu bắt buộc có header `Idempotency-Key`. Bấm hai lần chỉ ghi một khoản.

#### FR-PAY-06 Đảo bút toán và hủy khớp (M)

- Đảo một khoản thu tay ghi nhầm, hoặc hủy khớp một giao dịch gán nhầm, theo BR-18. Bắt buộc có lý do.

#### FR-PAY-07 Sổ tiền thừa và tiền cọc (M)

- Mỗi hợp đồng có hai sổ `CREDIT` và `DEPOSIT`. Số dư bằng tổng các dòng, không lưu riêng.
- Sổ chỉ thêm dòng, không sửa, không xóa. Chủ trọ xem được từng dòng và lý do.

#### FR-PAY-08 Ghi nhận hoàn tiền (M)

- Khi hợp đồng `ENDED` hoặc `CANCELLED`, chủ trọ ghi số tiền đã hoàn, ngày hoàn và ghi chú. Số tiền không vượt số dư, nếu không trả `REFUND_EXCEEDS_BALANCE`.
- Hệ thống chỉ ghi sổ, không chuyển tiền.

### 3.7 Thông báo (NOTI)

#### FR-NOTI-01 Email hóa đơn và biên nhận (M)

- Khi phát hành: gửi số tiền, hạn trả, mã thanh toán, tài khoản nhận, ảnh QR và liên kết xem chi tiết. Người thuê trả được ngay từ email mà không cần đăng nhập.
- Khi hóa đơn nhận thêm tiền: gửi số vừa nhận và số còn lại.
- Khi hủy hợp đồng, kể cả tự hủy: gửi lý do, số tiền sẽ hoàn hoặc đền và lời nhắc không chuyển tiền bằng mã cũ.
- Email được ghi vào bảng `notifications` trong cùng giao dịch với nghiệp vụ, tiến trình nền gửi sau. Lỗi thì thử lại sau 1, 5, 15 và 60 phút; hỏng cả 5 lần thì chuyển `FAILED` và báo trên màn hình chủ trọ.
- Người thuê không có email thì bỏ qua và hiện nhãn “Chưa có email”.

#### FR-NOTI-02 Nhắc hạn và nhắc nợ (M)

- Mỗi ngày lúc 08:00 gửi email nhắc theo lịch ở BR-23.

### 3.8 Báo cáo và nhật ký (RPT, AUD)

#### FR-RPT-01 Bảng điều khiển (M)

- Theo nhà trọ và kỳ: phải thu, đã thu, còn nợ, số phòng theo trạng thái.
- Danh sách cần xử lý: hóa đơn quá hạn, giao dịch chưa khớp, hợp đồng chờ nhận phòng cần quyết định (BR-26), hợp đồng hết hạn trong 30 ngày, hợp đồng đã đóng còn tiền phải hoàn, email gửi lỗi. Kèm theo là các hợp đồng tự hủy trong 7 ngày qua, để chủ trọ biết phòng đã trống.

#### FR-RPT-02 Báo cáo doanh thu (S)

- Doanh thu 12 tháng gần nhất theo BR-25, tách tiền phòng, điện, nước, dịch vụ. Xuất CSV mã UTF-8 có BOM để Excel mở đúng dấu.

#### FR-RPT-03 Đối chiếu tiền điện với hóa đơn điện lực (S)

- Chủ trọ nhập tổng tiền trên hóa đơn điện lực của kỳ. Hệ thống so với tổng tiền điện đã thu của người thuê và cảnh báo theo BR-24 khi thu vượt.

#### FR-AUD-01 Nhật ký thay đổi (M)

- Ghi lại: đổi giá, sửa hợp đồng, đổi hạn giữ phòng, hủy hợp đồng (kể cả tự hủy), nhập hoặc sửa chỉ số, phát hành và hủy hóa đơn, ghi và đảo tiền, khớp và hủy khớp, thanh lý, hoàn tiền, ẩn danh, tạo lại khóa webhook.
- Mỗi dòng có người làm, thời điểm, hành động, dữ liệu trước và sau, mã truy vết. Không ghi mật khẩu, khóa bí mật và số giấy tờ.
- Trang chi tiết hợp đồng và hóa đơn hiện nhật ký của chính nó.

## 4. Quy tắc nghiệp vụ

Mọi ví dụ số trong mục này đã được tính bằng bản chạy thử trên PostgreSQL 19. Dùng chúng làm dữ liệu cho unit test ở giai đoạn P3 (mục 12).

### 4.1 Kỳ, ngày ở và làm tròn

**BR-01 Nội dung hóa đơn tháng.** Hóa đơn kỳ P gồm tiền phòng, dịch vụ `FIXED` và `PER_PERSON` của tháng P, cùng điện nước dùng từ lần chốt trước đến lần chốt của kỳ P.

**BR-02 Khi nào cần chỉ số.** Ngày chốt của kỳ P là ngày `billing_day` trong tháng P. Một dịch vụ `METERED` cần chỉ số chốt ở kỳ P khi chỉ số đầu của nó được ghi trước ngày chốt đó. Ví dụ ngày chốt là 1 và nhận phòng 10/03: kỳ 03 không có điện nước, kỳ 04 tính từ 10/03 đến lần chốt 01/04.

**BR-03 Tiền theo ngày ở.** Số ngày ở trong tháng P là số ngày chung giữa tháng P và khoảng từ `billing_from` đến `move_out_date` (chưa có thì coi là vô hạn), tính cả hai đầu.

```text
amount = round(quantity × unit_price × occupied_days / days_in_month)
```

Áp dụng cho dòng `RENT` (số lượng 1, đơn giá là `monthly_rent`), `FIXED` và `PER_PERSON`. Ví dụ tiền phòng 2.500.000, ở 22 trên 31 ngày của tháng 3: 2.500.000 × 22 / 31 = 1.774.194.

**BR-04 Làm tròn.** Mỗi dòng làm tròn một lần ở bước cuối, về đồng, nửa lên (`HALF_UP`). Tổng hóa đơn là tổng các dòng đã làm tròn. Không dùng `float` hay `double` cho tiền, số lượng và đơn giá.

### 4.2 Điện, nước và dịch vụ

**BR-05 Sản lượng.** `previous_value` là `current_value` của lần ghi trước trong cùng hợp đồng và dịch vụ.

```text
bình thường:     consumption = current_value − previous_value
thay đồng hồ:    consumption = (old_final_value − previous_value) + (current_value − new_start_value)
```

Ví dụ lần trước 1.524, đồng hồ cũ dừng ở 1.550, đồng hồ mới bắt đầu từ 0 và đang chỉ 60: 26 + 60 = 86 kWh.

**BR-06 Đơn giá áp dụng.** Đơn giá tại ngày D là dòng giá có `effective_from` lớn nhất không vượt quá D. Không có dòng giá nào thì trả `PRICE_MISSING`.

- `METERED`: D là ngày ghi của chỉ số trước. Nhờ vậy giá đổi giữa kỳ chỉ áp dụng từ kỳ kế tiếp.
- `FIXED` và `PER_PERSON`: D là ngày đầu tháng P, hoặc `billing_from` nếu muộn hơn.

Ví dụ giá điện 2.400 từ 01/01 và 2.300 từ 15/04. Lần chốt 01/05 vẫn tính 2.400 vì chỉ số trước ghi ngày 01/04; lần chốt 01/06 tính 2.300.

**BR-07 Một giá (`FLAT`).** `amount = round(consumption × unit_price)`. Đơn giá nhập vào là giá cuối cùng người thuê trả, đã gồm thuế.

**BR-08 Bậc thang theo số người (`TIERED`).** [Cứ 4 người thuê được tính một định mức](https://thuvienphapluat.vn/hoi-dap-phap-luat/quy-dinh-ve-thu-tien-dien-nha-tro-2026-nhu-the-nao-138089756.html), nên mỗi ngưỡng của biểu giá nhân với `occupant_count / 4` rồi tính lũy tiến.

```text
limit[i] = tiers[i].upTo × occupant_count / 4        (bậc cuối không có giới hạn)
kwh[i]   = phần sản lượng nằm giữa limit[i−1] và limit[i]
amount   = round(Σ kwh[i] × tiers[i].price)
```

Ví dụ 88 kWh theo biểu giá ở phụ lục E, chưa thuế:

| Số người | Cách chia | Tiền (đồng) |
| --- | --- | --- |
| 1 | 25 × 1.901 + 25 × 2.289 + 38 × 2.894 | 214.722 |
| 2 | 50 × 1.901 + 38 × 2.289 | 182.032 |
| 4 | 88 × 1.901 | 167.288 |

**BR-09 Số lượng dịch vụ.** `FIXED` lấy `contract_services.quantity`, ví dụ 2 xe. `PER_PERSON` lấy `occupant_count`. Cả hai tính theo ngày ở (BR-03).

### 4.3 Vòng đời hóa đơn

**BR-10 Phát hành.** Thứ tự bắt buộc:

1. Khóa dòng hợp đồng (BR-22). Hóa đơn không còn `DRAFT` thì trả `INVOICE_NOT_DRAFT`.
2. Dựng lại các dòng do hệ thống tạo. Tổng mới khác `expectedTotal` mà chủ trọ đang xem thì lưu bản nháp mới, không phát hành và trả `DRAFT_CHANGED`.
3. Thiếu chỉ số trả `READING_MISSING`, thiếu đơn giá trả `PRICE_MISSING`, tổng âm trả `NEGATIVE_TOTAL`.
4. Ghi `issue_date` là hôm nay, `due_date = issue_date + due_days` (riêng hóa đơn cọc là `start_date`, hoặc hôm nay nếu ngày đó đã qua), sinh `payment_code` (BR-13).
5. Chuyển `ISSUED`; tổng bằng 0 thì chuyển thẳng `PAID`.
6. Tự trừ tiền thừa theo BR-16. Hóa đơn cọc và hóa đơn thanh lý bỏ qua bước này.
7. Xếp email `INVOICE_ISSUED` và ghi nhật ký.

**BR-11 Quá hạn.** Hóa đơn quá hạn khi hôm nay sau `due_date` và trạng thái là `ISSUED` hoặc `PARTIALLY_PAID`. Hóa đơn của hợp đồng `CANCELLED` không tính là quá hạn. Đây là giá trị suy ra khi đọc, không phải trạng thái lưu trong cơ sở dữ liệu.

**BR-12 Không sửa hóa đơn đã phát hành.** Khi phát hiện sai:

- Chưa có khoản trả nào ngoài tiền thừa tự trừ: hủy (`VOID`) kèm lý do. Khoản `CREDIT` đã trừ được đảo và tiền thừa trở lại sổ (`CREDIT_RESTORED`). Chỉ số của kỳ mở khóa. Bản lập lại có mã thanh toán mới.
- Đã có tiền trả vào: không hủy được, trả `INVOICE_HAS_PAYMENTS`. Chủ trọ bù trừ bằng dòng `ADJUSTMENT` ở kỳ sau, hoặc đảo khoản thu nhầm rồi mới hủy.

### 4.4 Tiền vào

**BR-13 Mã thanh toán.** `PT` kèm 8 chữ số ngẫu nhiên, duy nhất toàn hệ thống; trùng thì sinh lại. Một hóa đơn giữ một mã suốt đời, kể cả khi trả nhiều lần.

**BR-14 Tìm hóa đơn cho giao dịch.**

1. Lấy trường `code` nếu khớp `^PT[0-9]{8}$`.
2. Không khớp thì đổi `content` sang chữ hoa và tìm `PT[0-9]{8}`. Vẫn không có thì bỏ mọi ký tự không phải chữ và số rồi tìm lại.
3. Tìm hóa đơn có mã đó và cùng `owner_id` với tài khoản nhận tiền.
4. Không thấy hóa đơn, hoặc hợp đồng đã `CANCELLED`: để giao dịch `UNMATCHED`.
5. Thấy hóa đơn: phân bổ cho hợp đồng đó theo BR-15. Hóa đơn đã `PAID` hoặc `VOID` không nhận thêm tiền, nên bắt đầu từ bước 2 của BR-15.

**BR-15 Phân bổ.** Với số tiền nhận được, lần lượt:

1. Trả cho hóa đơn có mã, tối đa bằng số còn lại.
2. Còn dư thì trả các hóa đơn `ISSUED` và `PARTIALLY_PAID` khác của cùng hợp đồng, theo `due_date` rồi `created_at` tăng dần.
3. Vẫn dư thì ghi sổ `CREDIT` với lý do `OVERPAID`.

Mỗi hóa đơn nhận tiền có một dòng `payments` gắn với giao dịch ngân hàng, ngày trả là ngày giao dịch. Sau mỗi dòng, tính lại `paid_amount`: đủ thì `PAID`, thiếu thì `PARTIALLY_PAID`.

**BR-16 Tiền thừa.** Khi phát hành, hệ thống trả trước `min(số dư CREDIT, tổng hóa đơn)` bằng một dòng `payments` phương thức `CREDIT` và ghi sổ `CREDIT_APPLIED` với số âm. Hóa đơn thanh lý dùng tiền thừa theo BR-20.

**BR-17 Tiền cọc.** Mọi khoản trả vào hóa đơn `DEPOSIT` ghi sổ `DEPOSIT_RECEIVED`. Kỳ của hóa đơn cọc là tháng của `start_date`. Tiền cọc không phải doanh thu, chỉ dùng khi thanh lý (BR-20) hoặc hủy hợp đồng (FR-CONT-07). Hóa đơn cọc không hủy riêng được (`INVOICE_NOT_VOIDABLE`), chỉ hủy theo hợp đồng. Giữ phòng, mất cọc và đền cọc theo mục 4.9.

**BR-18 Đảo và hủy khớp.**

- Khoản thu tay: ghi `reversed_at` và lý do, tính lại hóa đơn. Nếu là hóa đơn cọc thì ghi sổ `DEPOSIT_REVERSED`.
- Giao dịch ngân hàng: đảo mọi khoản trả sinh từ giao dịch, ghi `OVERPAID_REVERSED` cho phần tiền thừa, đưa giao dịch về `UNMATCHED`.
- Từ chối khi tiền thừa đã dùng (`CREDIT_ALREADY_USED`), tiền cọc đã mất, đã đền, đã hoàn hoặc đã trừ nợ (`DEPOSIT_ALREADY_USED`) hoặc hợp đồng đã kết thúc (`CONTRACT_ENDED`).
- Không bao giờ xóa dòng `payments`.

**BR-19 Các dòng sổ hợp lệ.**

| Sổ | Lý do | Dấu | Khi nào |
| --- | --- | --- | --- |
| `CREDIT` | `OVERPAID` | + | Người thuê chuyển thừa |
| `CREDIT` | `RENT_REFUND` | + | Hoàn tiền phòng những ngày không ở |
| `CREDIT` | `CREDIT_RESTORED` | + | Hủy hóa đơn đã trừ tiền thừa |
| `CREDIT` | `CREDIT_APPLIED` | − | Trừ vào hóa đơn |
| `CREDIT` | `OVERPAID_REVERSED` | − | Hủy khớp giao dịch |
| `CREDIT` | `CREDIT_REFUNDED` | − | Đã hoàn cho người thuê |
| `DEPOSIT` | `DEPOSIT_RECEIVED` | + | Trả hóa đơn cọc |
| `DEPOSIT` | `DEPOSIT_COMPENSATION` | + | Chủ trọ đền cọc |
| `DEPOSIT` | `DEPOSIT_REVERSED` | − | Đảo khoản trả cọc |
| `DEPOSIT` | `DEPOSIT_APPLIED` | − | Trừ nợ khi thanh lý |
| `DEPOSIT` | `DEPOSIT_FORFEITED` | − | Khách mất cọc |
| `DEPOSIT` | `DEPOSIT_REFUNDED` | − | Đã hoàn cọc |

### 4.5 Thanh lý

**BR-20 Thanh lý hợp đồng.** Gọi M là tháng của `move_out_date`. Điều kiện:

| Kiểm tra | Mã lỗi khi không đạt |
| --- | --- |
| Hợp đồng đang `ACTIVE` | `CONTRACT_NOT_ACTIVE` |
| Đã có `move_out_date` và không ở tương lai | `MOVE_OUT_DATE_REQUIRED` |
| Đủ chỉ số cuối cho mọi dịch vụ `METERED` | `FINAL_READING_MISSING` |
| Không còn bản nháp nào của hợp đồng | `DRAFT_INVOICE_EXISTS` |
| Mọi kỳ trước M đã có hóa đơn tháng | `MONTHLY_INVOICE_MISSING` |
| Không có hóa đơn tháng của kỳ sau M | `FUTURE_INVOICE_EXISTS` |
| Chọn `FORFEIT` hoặc `COMPENSATE` thì phải đúng điều kiện của BR-27 | `DEPOSIT_HANDLING_NOT_ALLOWED` |

Các bước, tất cả trong một giao dịch:

1. Lập và phát hành hóa đơn `SETTLEMENT` kỳ M gồm điện nước từ lần chốt trước đến chỉ số cuối và phí phát sinh. Kỳ M chưa có hóa đơn tháng thì thêm tiền phòng và dịch vụ của M theo ngày ở. Tổng bằng 0 thì không lập.
2. Nếu kỳ M đã có hóa đơn tháng và chủ trọ chọn hoàn tiền phòng: tính lại tiền phòng và dịch vụ của M đến hết ngày trả phòng, phần đã tính dư ghi sổ `RENT_REFUND`.
3. Dùng tiền thừa trả các hóa đơn còn nợ, hạn cũ trước.
4. Chủ trọ chọn `FORFEIT` hoặc `COMPENSATE` thì ghi sổ khoản mất cọc hoặc đền cọc (BR-27).
5. Dùng số cọc đang giữ trả tiếp các hóa đơn còn nợ, hạn cũ trước.
6. Chuyển hợp đồng sang `ENDED`. Số dư `CREDIT` và `DEPOSIT` còn lại là số chủ trọ phải hoàn. Hóa đơn còn nợ vẫn trả được bằng QR như bình thường.

### 4.6 Chống trùng và khóa

**BR-21 Chống trùng.** Dựa vào ràng buộc UNIQUE của cơ sở dữ liệu, không dựa vào việc kiểm tra trước rồi mới ghi.

| Tình huống | Khóa duy nhất |
| --- | --- |
| Webhook gửi lặp | `bank_account_id` và `provider_tx_id` |
| Tạo hóa đơn tháng nhiều lần | `contract_id`, `type`, `period` với hóa đơn chưa hủy |
| Bấm “Đã thu” hai lần | `idempotency_key` |
| Gửi email trùng | `dedupe_key` |
| Hai hợp đồng cùng ở một phòng | `room_id` với hợp đồng `ACTIVE` |

**BR-22 Khóa.** Mọi thao tác ghi tiền hoặc đổi trạng thái hóa đơn của một hợp đồng PHẢI mở đầu bằng `SELECT … FROM contracts WHERE id = ? FOR UPDATE`, rồi đọc lại dữ liệu sau khi có khóa. Không gọi mạng khi đang giữ khóa.

### 4.7 Nhắc nợ, cảnh báo và báo cáo

**BR-23 Lịch nhắc.** Chỉ nhắc hóa đơn `ISSUED` hoặc `PARTIALLY_PAID` của hợp đồng chưa `CANCELLED`. Mỗi hóa đơn nhận mỗi loại tối đa một lần; mỗi lần chạy chỉ gửi mốc gần nhất đã tới mà chưa gửi.

| Mốc | Loại |
| --- | --- |
| 2 ngày trước hạn | `DUE_SOON` |
| Quá hạn 1 ngày | `OVERDUE_1` |
| Quá hạn 4 ngày | `OVERDUE_4` |
| Quá hạn 7 ngày | `OVERDUE_7` |

**BR-24 Cảnh báo tiền điện.** Cả hai đều là cảnh báo, không chặn thao tác:

- Giá `FLAT` của điện cao hơn `ELECTRICITY_WARN_PRICE`. Căn cứ: khi cho thuê dưới 12 tháng và chủ nhà không kê khai đủ số người, [giá bậc 2 áp dụng cho toàn bộ sản lượng](https://thuvienphapluat.vn/hoi-dap-phap-luat/quy-dinh-ve-thu-tien-dien-nha-tro-2026-nhu-the-nao-138089756.html).
- Tổng tiền điện trên các hóa đơn đã phát hành của kỳ vượt số tiền hóa đơn điện lực. Ngày ghi điện của điện lực có thể lệch ngày chốt, nên đây là dấu hiệu để kiểm tra lại.

**BR-25 Doanh thu kỳ P.** Tổng hóa đơn `MONTHLY` và `SETTLEMENT` đã phát hành, chưa hủy của kỳ P, trừ `RENT_REFUND` của kỳ P (theo `invoice_id` trên dòng sổ). Không gồm tiền cọc; `DEPOSIT_FORFEITED` hiện riêng là thu nhập khác, `DEPOSIT_COMPENSATION` là chi phí khác, cả hai theo tháng của `occurred_on`. Đã thu là tổng `paid_amount` của các hóa đơn đó, còn nợ là phần chênh lệch.

### 4.8 Ví dụ xuyên suốt

Phòng P101, nhà trọ chốt ngày 1, hạn trả 5 ngày. Tiền phòng 2.500.000, cọc 2.500.000, 2 người ở. Đơn giá: điện 2.400/kWh, nước 15.000/m³, rác 30.000, internet 100.000, gửi xe 80.000 × 2 xe, vệ sinh 20.000/người. Dịch vụ cố định đủ tháng là 330.000.

| Ngày (2027) | Sự kiện | Kết quả phải đúng |
| --- | --- | --- |
| 05/03 | Chuyển 2.500.000 với mã hóa đơn cọc | Hóa đơn cọc `PAID`, cọc đang giữ 2.500.000 |
| 10/03 | Nhận phòng, chỉ số đầu: điện 1.250, nước 210. Phát hành kỳ 03 | 1.774.194 + 21.290 + 70.968 + 113.548 + 28.387 = 2.008.387 |
| 12/03 | Chuyển 2.008.387 | Kỳ 03 `PAID` |
| 01/04 | Chốt điện 1.338, nước 216. Phát hành kỳ 04 | 2.500.000 + 330.000 + 88 × 2.400 + 6 × 15.000 = 3.131.200, hạn 06/04 |
| 03/04 | Chuyển 2.000.000 | Kỳ 04 `PARTIALLY_PAID`, còn 1.131.200 |
| 03/04 | SePay gửi lại đúng giao dịch đó 3 lần | Không có gì thay đổi |
| 04/04 | Chuyển 1.500.000 | Kỳ 04 `PAID`, tiền thừa 368.800 |
| 01/05 | Chốt điện 1.430, nước 222. Phát hành kỳ 05 | Tổng 3.140.800, tự trừ 368.800, còn 2.772.000 |
| 01/05 | Hủy hóa đơn kỳ 05 rồi lập lại | Tiền thừa trở về 368.800 rồi lại được trừ |
| 01/06 | Chốt điện 1.524, nước 228. Phát hành kỳ 06 | Tổng 3.145.600 |
| 03/06 | Chuyển 5.000.000 với mã kỳ 06 | Kỳ 06 `PAID`, 1.854.400 trả kỳ 05, kỳ 05 còn 917.600 |
| 05/06 | Chuyển 917.600, nội dung “chuyen tien phong 101” | `UNMATCHED`; chủ trọ gán vào kỳ 05 thì kỳ 05 `PAID` |
| 01/07 | Thay đồng hồ điện (cũ 1.550, mới 0, đang chỉ 60), nước 234. Phát hành kỳ 07, thu tiền mặt | Điện 86 kWh, tổng 3.126.400, `PAID` |
| 01/08 | Chốt điện 150, nước 240. Phát hành kỳ 08, chưa trả | Tổng 3.136.000 |
| 15/08 | Trả phòng: điện 190, nước 243, phí vệ sinh 150.000, có hoàn tiền phòng | Phải hoàn 533.646, theo bảng dưới |

Các bước thanh lý ngày 15/08:

| Bước | Tính | Kết quả |
| --- | --- | --- |
| Hóa đơn thanh lý | 40 × 2.400 + 3 × 15.000 + 150.000 | 291.000 |
| Hoàn tiền phòng và dịch vụ | 2.830.000 − 1.369.354 (15 trên 31 ngày) | 1.460.646 vào sổ `CREDIT` |
| Tiền thừa trả kỳ 08 | 3.136.000 − 1.460.646 | Kỳ 08 còn nợ 1.675.354 |
| Tiền cọc trả kỳ 08 | 2.500.000 − 1.675.354 | Cọc còn 824.646 |
| Tiền cọc trả hóa đơn thanh lý | 824.646 − 291.000 | Cọc còn 533.646, phải hoàn cho người thuê |

### 4.9 Đặt cọc và giữ phòng

Phòng chỉ được giữ có thời hạn cho đến khi tiền về. Đã nhận tiền của khách thì hệ thống không tự hủy hợp đồng, chủ trọ là người quyết định.

*Diagram: Bên nào dừng hợp đồng thì bên đó chịu phần tiền cọc (Vòng đời tiền cọc)*

+ Chờ cọc · PENDING · chưa đủ tiền giữ chỗ
+ Đã cọc · PENDING · đã đủ tiền giữ chỗ
+ Đang ở · ACTIVE · đã trả đủ tiền cọc
+ Tự hủy · chưa từng nhận tiền, phòng trống trở lại
+ Dừng hợp đồng: bên nào dừng? (highlighted)
+ Khách dừng: mất cọc
  + FORFEIT · chủ trọ giữ cọc,
  + khách vẫn trả các khoản còn nợ
+ Đúng hạn: hoàn cọc
  + REFUND · trừ nợ rồi trả khách,
  + cả khi hai bên thống nhất dừng
+ Chủ trọ dừng: hoàn và đền
  + COMPENSATE · trả lại cọc và
  + đền thêm một khoản bằng cọc
+ Chờ cọc → Đã cọc: nhận đủ · tiền giữ chỗ
+ Đã cọc → Đang ở: trả đủ cọc, nhận phòng
+ Chờ cọc → Tự hủy: quá hạn giữ phòng
+ Đã cọc → Dừng hợp đồng: bên nào dừng?: hủy hợp đồng
+ Đang ở → Dừng hợp đồng: bên nào dừng?: thanh lý
+ Dừng hợp đồng: bên nào dừng? → Khách dừng: mất cọc, Đúng hạn: hoàn cọc, Chủ trọ dừng: hoàn và đền

Chủ trọ cũng hủy tay được hợp đồng còn “chờ cọc”. Khi trả phòng trước hạn, khách chỉ mất cọc nếu hợp đồng có điều khoản đó (BR-27).

**BR-26 Giữ phòng.** Hợp đồng có tiền cọc dùng ba giá trị:

| Giá trị | Nghĩa | Mặc định |
| --- | --- | --- |
| `holding_amount` | Số tiền phải nhận được thì phòng mới được giữ | Toàn bộ tiền cọc. Nhập nhỏ hơn khi khách chỉ đặt trước một phần |
| `hold_until` | Thời điểm cuối cùng để nhận số tiền đó | Lúc lập hợp đồng cộng `hold_hours` của nhà trọ (48 giờ). Nhập bù khách đang ở (`start_date` đã qua) thì để trống, tức là giữ không thời hạn |
| `due_date` của hóa đơn cọc | Hạn trả đủ tiền cọc | Ngày nhận phòng dự kiến (BR-10) |

Phòng “chờ cọc” chuyển sang “đã cọc” khi `paid_amount` của hóa đơn cọc đạt `holding_amount`. Hợp đồng không thu cọc cũng tính là “đã cọc”.

Mỗi 15 phút, hệ thống tự hủy hợp đồng `PENDING` khi cả bốn điều sau đều đúng:

1. Đã quá `hold_until` hơn 60 phút. Khoảng chờ này dành cho webhook đến muộn, vì SePay còn gửi lại trong khoảng 33 phút (mục 8.4).
2. Hóa đơn cọc chưa từng có khoản trả nào, kể cả khoản đã đảo.
3. Không có giao dịch `UNMATCHED` nào của cùng chủ trọ, nhận sau lúc lập hợp đồng, có số tiền bằng `holding_amount` hoặc `deposit_amount`. Đó có thể là tiền cọc chuyển thiếu mã.
4. Tài khoản nhận tiền của nhà trọ đang bật và có nhận webhook trong 30 ngày qua (`last_webhook_at`). Thiếu điều này thì hệ thống không chắc mình thấy được tiền về.

Trước khi ghi, khóa hợp đồng (BR-22) rồi kiểm tra lại cả bốn điều. Tự hủy gồm: hợp đồng sang `CANCELLED` với lý do `HOLD_EXPIRED`, hóa đơn cọc sang `VOID`, xếp email `CONTRACT_CANCELLED` và ghi nhật ký. Tiền về sau đó nằm ở `UNMATCHED` (BR-14).

Hợp đồng cần chủ trọ quyết định là hợp đồng `PENDING` đã quá `hold_until` mà chưa đủ `holding_amount`, hoặc đã quá `start_date` mà khách chưa nhận phòng. Chủ trọ gia hạn, cho nhận phòng hoặc hủy.

**BR-27 Mất cọc và đền cọc.** Khi hủy hợp đồng (FR-CONT-07) hoặc thanh lý (FR-CONT-06), chủ trọ chọn một cách xử lý số cọc đang giữ:

| Cách | Hủy trước khi nhận phòng | Thanh lý | Ghi sổ `DEPOSIT` |
| --- | --- | --- | --- |
| `REFUND` | Mọi lý do | Mọi trường hợp, là mặc định | Không ghi thêm, số dư chờ hoàn |
| `FORFEIT` | Khách đổi ý (`TENANT_WITHDREW`) | Khách trả phòng trước `end_date` và hợp đồng có `forfeit_on_early_exit` | `DEPOSIT_FORFEITED`, số âm |
| `COMPENSATE` | Chủ trọ đổi ý (`OWNER_WITHDREW`) | Chủ trọ lấy lại phòng trước `end_date` | `DEPOSIT_COMPENSATION`, số dương |

- Số tiền mất hoặc đền mặc định bằng số cọc đang giữ, sửa được theo thỏa thuận trong hợp đồng. Khoản mất không vượt số cọc đang giữ.
- Sai điều kiện, sai số tiền, hoặc chưa nhận đồng cọc nào mà chọn `FORFEIT`, `COMPENSATE` thì trả `DEPOSIT_HANDLING_NOT_ALLOWED`.
- Khi thanh lý, bút toán này ghi trước bước dùng cọc trả nợ (BR-20). Mất toàn bộ cọc thì các hóa đơn còn nợ vẫn phải trả.
- Hai bên cùng có lỗi hoặc gặp việc bất khả kháng thì chọn `REFUND`. Căn cứ pháp lý ở mục 2.5.

**Ví dụ.** Lập hợp đồng lúc 10:00 ngày 05/03/2027: tiền cọc 2.500.000, tiền giữ chỗ 500.000, nhận phòng ngày 10/03, giữ phòng 48 giờ.

| Thời điểm (2027) | Sự kiện | Kết quả phải đúng |
| --- | --- | --- |
| 05/03 10:00 | Lập hợp đồng | Phòng “chờ cọc”, giữ đến 10:00 07/03. QR mang 500.000, hạn trả đủ cọc 10/03 |
| 06/03 | Chuyển 500.000 | Hóa đơn cọc `PARTIALLY_PAID`, phòng “đã cọc”, QR mang 2.000.000 |
| 10/03 | Chuyển 2.000.000 rồi nhận phòng | Hóa đơn cọc `PAID`, cọc đang giữ 2.500.000 |

Khi hợp đồng dừng:

| Tình huống | Tính | Kết quả phải đúng |
| --- | --- | --- |
| Không ai chuyển tiền, qua 11:00 07/03 | Chưa có khoản trả nào | Tự hủy với `HOLD_EXPIRED`, phòng trống |
| Đã chuyển 500.000, khách đổi ý, `FORFEIT` | 500.000 − 500.000 | Không phải hoàn; thu nhập khác 500.000 |
| Đã chuyển 500.000, chủ trọ đổi ý, `COMPENSATE` | 500.000 + 500.000 | Phải trả khách 1.000.000 |
| Thanh lý 15/08 như mục 4.8, khách trả trước hạn, `FORFEIT` | 1.675.354 + 291.000 | Cọc đang giữ về 0, khách còn nợ 1.966.354 |
| Thanh lý 15/08 như mục 4.8, chủ trọ lấy lại phòng, `COMPENSATE` | 2.500.000 + 2.500.000 − 1.966.354 | Phải trả khách 3.033.646 |

## 5. Use case chính

Năm luồng dưới đây phủ trọn vòng đời của một hợp đồng, từ lúc đặt cọc đến lúc trả phòng.

### UC-01 Lập hợp đồng và nhận phòng

- **Tác nhân:** chủ trọ, người thuê.
- **Điều kiện trước:** phòng trống, nhà trọ đã có dịch vụ và đơn giá.
- **Kết quả:** hợp đồng `ACTIVE`, sổ `DEPOSIT` bằng tiền cọc.

Luồng chính:

1. Chủ trọ tạo hồ sơ người thuê và ghi nhận việc đồng ý lưu thông tin (FR-CONT-01).
2. Chủ trọ lập hợp đồng với tiền phòng, tiền cọc, tiền giữ chỗ, hạn giữ phòng và dịch vụ. Hệ thống phát hành hóa đơn cọc và gửi email, phòng chuyển sang “chờ cọc” (FR-CONT-02).
3. Người thuê trả tiền giữ chỗ hoặc trả đủ tiền cọc bằng QR theo UC-03. Phòng chuyển sang “đã cọc”; phần còn lại trả trước khi nhận phòng.
4. Ngày nhận phòng, chủ trọ nhập chỉ số đầu và bấm “Nhận phòng” (FR-CONT-03).
5. Kỳ nào đã tới ngày chốt thì có ngay bản nháp để phát hành.

Nhánh khác:

- Bước 3, người thuê trả cọc bằng tiền mặt: chủ trọ ghi thu tay (FR-PAY-05).
- Bước 3, hết hạn giữ phòng mà chưa có tiền: hệ thống tự hủy, phòng trống trở lại (FR-CONT-08).
- Bước 3, tiền về sau khi đã tự hủy: giao dịch nằm ở `UNMATCHED`. Chủ trọ lập hợp đồng mới rồi gán vào hóa đơn cọc mới, hoặc trả lại tiền và bỏ qua giao dịch kèm lý do.
- Trước bước 4, một bên đổi ý: chủ trọ hủy hợp đồng và xử lý tiền cọc theo BR-27 (FR-CONT-07).
- Bước 4, cọc chưa đủ: hệ thống trả `DEPOSIT_NOT_PAID`.

### UC-02 Chốt tháng

- **Tác nhân:** bộ lập lịch, chủ trọ.
- **Điều kiện trước:** đã tới ngày chốt của nhà trọ.
- **Kết quả:** mọi phòng đang ở có hóa đơn đã phát hành, người thuê nhận email.

Luồng chính:

1. Lúc 00:10 hệ thống tạo bản nháp cho từng hợp đồng, gắn nhãn “Thiếu chỉ số”.
2. Chủ trọ mở màn hình “Nhập chỉ số”, gõ số điện nước lần lượt từng phòng và lưu.
3. Bản nháp tự tính lại. Chủ trọ xem cảnh báo bất thường, thêm phụ thu hoặc giảm trừ nếu có.
4. Chủ trọ chọn tất cả và bấm “Phát hành”.
5. Hệ thống phát hành từng hóa đơn theo BR-10 và gửi email.

Nhánh khác:

- Bước 2, chỉ số mới nhỏ hơn lần trước: sửa lại hoặc khai thay đồng hồ (FR-METER-02).
- Bước 5, vài hóa đơn bị lỗi: các hóa đơn khác vẫn phát hành, màn hình liệt kê hóa đơn lỗi kèm lý do.
- Sau bước 5 mới phát hiện sai: xử lý theo BR-12.

### UC-03 Người thuê trả tiền bằng QR

- **Tác nhân:** người thuê, SePay.
- **Điều kiện trước:** hóa đơn `ISSUED` hoặc `PARTIALLY_PAID`, nhà trọ đã kết nối tài khoản ngân hàng.
- **Kết quả:** tiền được ghi đúng một lần vào đúng hợp đồng.

Luồng chính:

1. Người thuê mở email hoặc trang hóa đơn và quét QR bằng ứng dụng ngân hàng.
2. Ứng dụng điền sẵn số tiền và nội dung. Người thuê xác nhận.
3. SePay gửi webhook. Hệ thống xác thực, chống trùng, khớp và phân bổ (mục 8.2).
4. Trang hóa đơn tự chuyển sang “Đã thanh toán”. Người thuê nhận email biên nhận.

Nhánh khác:

- Chuyển thiếu: hóa đơn `PARTIALLY_PAID`, QR mới mang số còn lại.
- Chuyển thừa: trả nợ cũ trước, phần còn lại thành tiền thừa (BR-15).
- Xóa nội dung chuyển khoản: giao dịch vào danh sách chưa khớp, xử lý theo UC-04.
- SePay gửi lại: không ghi thêm.
- Máy chủ lỗi: trả 500 để SePay gửi lại (mục 8.4).

### UC-04 Xử lý giao dịch chưa khớp

- **Tác nhân:** chủ trọ.
- **Điều kiện trước:** có giao dịch `UNMATCHED`.
- **Kết quả:** giao dịch `MATCHED` hoặc `IGNORED`, có người xử lý và thời điểm.

Luồng chính:

1. Chủ trọ mở “Giao dịch chưa khớp” từ số đếm trên menu.
2. Hệ thống gợi ý hóa đơn có số còn lại bằng đúng số tiền.
3. Chủ trọ chọn hóa đơn, xem trước cách phân bổ rồi xác nhận.
4. Hệ thống phân bổ theo BR-15.

Nhánh khác:

- Không phải tiền trọ: bỏ qua kèm lý do.
- Gán nhầm: hủy khớp theo BR-18 rồi gán lại.
- Giao dịch vừa được xử lý ở tab khác: hệ thống trả `TRANSACTION_ALREADY_HANDLED`.

### UC-05 Trả phòng và thanh lý

- **Tác nhân:** chủ trọ.
- **Điều kiện trước:** hợp đồng `ACTIVE`.
- **Kết quả:** hợp đồng `ENDED`, biết chính xác số phải hoàn hoặc còn phải thu.

Luồng chính:

1. Người thuê báo trả phòng, chủ trọ ghi ngày trả phòng (FR-CONT-05).
2. Ngày trả phòng, chủ trọ nhập chỉ số cuối, phí phát sinh và chọn có hoàn tiền phòng hay không.
3. Hệ thống hiện bản xem trước theo từng bước như bảng cuối mục 4.8.
4. Chủ trọ xác nhận, hệ thống chạy BR-20.
5. Chủ trọ chuyển tiền hoàn ở ngoài hệ thống rồi ghi nhận (FR-PAY-08).

Nhánh khác:

- Có tiền vào giữa lúc xem trước và xác nhận: hệ thống trả `SETTLEMENT_CHANGED` và hiện bản mới.
- Tiền cọc không đủ trừ nợ: hợp đồng vẫn `ENDED`, hóa đơn còn lại vẫn mở để trả bằng QR.
- Trả phòng trước hạn: bước 2 có thêm lựa chọn xử lý tiền cọc (BR-27), bản xem trước tính theo lựa chọn đó.

## 6. Mô hình dữ liệu

Hệ thống có 20 bảng. DDL đầy đủ ở phụ lục A là bản chuẩn; mục này giải thích ý nghĩa và các chuyển trạng thái.

### 6.1 Sơ đồ quan hệ

Mọi khoản tiền đều quy về một hợp đồng, nên `contracts` là trung tâm của mô hình và là dòng được khóa khi ghi tiền.

*Diagram: Mọi khoản tiền đều quy về một hợp đồng (Quan hệ giữa các bảng chính)*

+ users · Tài khoản đăng nhập chủ trọ hoặc người thuê
+ properties · Nhà trọ ngày chốt, số ngày tới hạn
+ services · Dịch vụ đồng hồ, cố định, theo người
+ tenants · Hồ sơ người thuê số giấy tờ được mã hóa
+ rooms · Phòng giá niêm yết, sức chứa
+ service\_prices · Lịch sử đơn giá một giá hoặc bậc thang
+ ledger\_entries · Sổ tiền thừa, tiền cọc chỉ thêm, không sửa
+ contracts (highlighted) · Hợp đồng dòng được khóa khi ghi tiền
+ contract\_services · Dịch vụ của hợp đồng kèm số lượng
+ invoices · Hóa đơn cọc, tháng, thanh lý
+ meter\_readings · Chỉ số điện nước đầu, hằng tháng, cuối
+ bank\_transactions · Tiền vào do SePay báo mã giao dịch duy nhất
+ payments · Khoản trả vào hóa đơn đảo được, không xóa
+ invoice\_lines · Dòng hóa đơn khóa sau khi phát hành
+ bank\_accounts · Tài khoản nhận tiền khóa webhook riêng
+ Đầu chẻ ba là phía nhiều.
+ Lược bớt vài khóa phụ như owner\_id và các bảng phiên đăng nhập,
+ email, nhật ký, hóa đơn điện lực. Bản đầy đủ ở phụ lục A.
+ users → properties
+ properties → services
+ users → tenants
+ properties → rooms
+ services → service\_prices
+ rooms → contracts
+ tenants → contracts
+ contracts → ledger\_entries
+ contracts → contract\_services
+ contracts → meter\_readings
+ contracts → invoices
+ invoices → invoice\_lines
+ meter\_readings → invoice\_lines
+ invoices → payments
+ bank\_transactions → payments
+ bank\_accounts → bank\_transactions
+ users → bank\_accounts
+ services → contract\_services, meter\_readings

### 6.2 Các bảng

| Bảng | Nội dung | Ràng buộc đáng chú ý |
| --- | --- | --- |
| `users` | Tài khoản đăng nhập của chủ trọ và người thuê | Email duy nhất, không phân biệt hoa thường |
| `refresh_tokens`, `one_time_tokens` | Phiên đăng nhập, lời mời, đặt lại mật khẩu | Chỉ lưu mã băm của token |
| `properties` | Nhà trọ, ngày chốt, số ngày tới hạn, số giờ giữ phòng | `billing_day` từ 1 đến 28 |
| `rooms` | Phòng và giá thuê niêm yết | Mã phòng duy nhất trong nhà trọ |
| `services`, `service_prices` | Dịch vụ và lịch sử đơn giá | Điện phải là `METERED`; mỗi ngày hiệu lực một dòng giá |
| `bank_accounts` | Tài khoản nhận tiền và khóa webhook | Khóa lưu dạng mã hóa |
| `tenants` | Hồ sơ người thuê | Số giấy tờ mã hóa, giữ riêng 4 số cuối |
| `contracts` | Hợp đồng | Mỗi phòng tối đa một `ACTIVE` và một `PENDING`; đã hủy thì phải có `cancel_reason` |
| `contract_services` | Dịch vụ và số lượng của hợp đồng | Số lượng lớn hơn 0 |
| `meter_readings` | Chỉ số đầu, hằng tháng và cuối | `consumption` do cơ sở dữ liệu tự tính, không âm |
| `invoices` | Hóa đơn | Mỗi hợp đồng, loại và kỳ chỉ có một hóa đơn chưa hủy; trạng thái phải khớp `paid_amount` |
| `invoice_lines` | Các dòng của hóa đơn | Trigger chặn sửa khi hóa đơn không còn là bản nháp |
| `bank_transactions` | Tiền vào do SePay báo | `bank_account_id` và `provider_tx_id` duy nhất |
| `payments` | Khoản trả vào một hóa đơn | Số dương; thu tay bắt buộc có `idempotency_key` |
| `ledger_entries` | Sổ tiền thừa và tiền cọc | Chỉ thêm dòng; dấu phải khớp lý do |
| `notifications` | Hàng đợi email | `dedupe_key` duy nhất |
| `utility_bills` | Số tiền hóa đơn điện lực theo kỳ | Một dòng cho mỗi dịch vụ và kỳ |
| `audit_logs` | Nhật ký thay đổi | Chỉ thêm dòng |

### 6.3 Trạng thái

Chuyển trạng thái không có trong các bảng dưới đây thì bị từ chối với HTTP 409.

Hóa đơn:

*Diagram: Hóa đơn đi một chiều đến PAID, chỉ lùi khi đảo khoản trả (Trạng thái của hóa đơn)*

+ DRAFT · bản nháp
+ ISSUED · đã phát hành
+ PARTIALLY\_PAID · trả một phần
+ PAID (highlighted) · trả đủ
+ VOID · đã hủy, giữ lại để tra
+ xóa bản nháp
+ DRAFT → ISSUED: phát hành
+ ISSUED → PARTIALLY\_PAID: nhận một phần
+ PARTIALLY\_PAID → PAID: nhận đủ
+ ISSUED → PAID: nhận đủ ngay lần đầu
+ ISSUED → VOID: hủy khi chưa có tiền trả vào
+ DRAFT → xóa bản nháp
+ PAID → ISSUED, PARTIALLY\_PAID: đảo khoản trả hoặc hủy khớp

| Từ | Sang | Khi nào |
| --- | --- | --- |
| (mới) | `DRAFT` | Tạo bản nháp |
| `DRAFT` | (xóa) | Chủ trọ xóa bản nháp |
| `DRAFT` | `ISSUED` | Phát hành |
| `DRAFT` | `PAID` | Phát hành khi tổng bằng 0 |
| `ISSUED` | `PARTIALLY_PAID` | Nhận một phần tiền |
| `ISSUED`, `PARTIALLY_PAID` | `PAID` | Nhận đủ tiền |
| `PAID`, `PARTIALLY_PAID` | `PARTIALLY_PAID`, `ISSUED` | Đảo khoản trả hoặc hủy khớp |
| `ISSUED`, `PARTIALLY_PAID`, `PAID` | `VOID` | Hủy, khi không có khoản trả nào ngoài `CREDIT` |

Hợp đồng và giao dịch ngân hàng:

| Đối tượng | Từ | Sang | Khi nào |
| --- | --- | --- | --- |
| Hợp đồng | `PENDING` | `ACTIVE` | Nhận phòng |
| Hợp đồng | `PENDING` | `CANCELLED` | Chủ trọ hủy trước khi nhận phòng, hoặc tự hủy khi hết hạn giữ phòng |
| Hợp đồng | `ACTIVE` | `ENDED` | Thanh lý |
| Giao dịch | `UNMATCHED` | `MATCHED` | Khớp tự động hoặc gán tay |
| Giao dịch | `MATCHED` | `UNMATCHED` | Hủy khớp |
| Giao dịch | `UNMATCHED` | `IGNORED` | Bỏ qua kèm lý do |
| Giao dịch | `IGNORED` | `UNMATCHED` | Khôi phục |

### 6.4 Quy ước dữ liệu

- Khóa chính là `uuid`. Tiền là `bigint` tính bằng đồng. Số lượng và đơn giá là `numeric(12,2)`.
- Ngày nghiệp vụ là `date` theo giờ Việt Nam, thời điểm là `timestamptz`.
- Không xóa cứng dữ liệu, trừ bản nháp hóa đơn.
- Đổi lược đồ bằng migration Flyway mới, không sửa migration đã chạy.

### 6.5 Việc chạy nền

Giờ ghi theo múi giờ Việt Nam. Mọi việc chạy lại nhiều lần vẫn không gây trùng.

| Việc | Lịch | Ghi chú |
| --- | --- | --- |
| Tạo bản nháp hóa đơn | 00:10 hằng ngày | FR-INV-01 |
| Hủy hợp đồng hết hạn giữ phòng | Mỗi 15 phút | FR-CONT-08, BR-26 |
| Truy vấn toàn vẹn | 02:00 hằng ngày | Mục 11.3 |
| Nhắc hạn và nhắc nợ | 08:00 hằng ngày | FR-NOTI-02, BR-23 |
| Gửi email trong hàng đợi | Mỗi 60 giây | FR-NOTI-01; lấy việc bằng `FOR UPDATE SKIP LOCKED` |

## 7. Giao diện API

API theo kiểu REST, dùng JSON, tiền tố `/api/v1`. Tài liệu OpenAPI sinh từ code phải khớp mục này.

### 7.1 Quy ước

- Xác thực bằng `Authorization: Bearer <access token>`. Refresh token đi trong cookie.
- Tên trường dùng camelCase. Tiền là số nguyên. Ngày dạng `YYYY-MM-DD`, kỳ dạng `YYYY-MM`, thời điểm theo ISO 8601 có múi giờ.
- Danh sách nhận `page` (từ 0) và `size` (mặc định 20, tối đa 100), trả `items`, `page`, `size`, `total`.
- Lỗi theo RFC 9457 (`application/problem+json`), thêm `code` ở phụ lục B và `traceId`.
- Sai dữ liệu nhập trả 400 kèm danh sách `errors` theo từng trường, vi phạm nghiệp vụ trả 422, xung đột trạng thái trả 409.

### 7.2 Tài khoản

| Endpoint | Vai trò | Việc | Yêu cầu |
| --- | --- | --- | --- |
| `POST /auth/register` | Công khai | Đăng ký chủ trọ | FR-AUTH-01 |
| `POST /auth/login` | Công khai | Đăng nhập | FR-AUTH-02 |
| `POST /auth/refresh` | Cookie | Đổi token mới | FR-AUTH-02 |
| `POST /auth/logout` | Đã đăng nhập | Thu hồi phiên | FR-AUTH-02 |
| `GET /me` | Đã đăng nhập | Thông tin tài khoản | FR-AUTH-02 |
| `POST /auth/accept-invite` | Công khai | Nhận lời mời: đặt mật khẩu mới, hoặc gửi kèm access token để liên kết tài khoản sẵn có | FR-AUTH-03 |
| `POST /auth/forgot-password` | Công khai | Xin liên kết đặt lại | FR-AUTH-05 |
| `POST /auth/reset-password` | Công khai | Đặt mật khẩu mới | FR-AUTH-05 |

### 7.3 Nhà trọ, phòng, dịch vụ (OWNER)

| Endpoint | Việc | Yêu cầu |
| --- | --- | --- |
| `GET, POST /properties` | Danh sách, tạo nhà trọ | FR-PROP-01 |
| `GET, PATCH /properties/{id}` | Xem, sửa | FR-PROP-01 |
| `POST /properties/{id}/archive` | Lưu trữ | FR-PROP-01 |
| `GET, POST /properties/{id}/rooms` | Danh sách phòng; tạo một phòng hoặc một dãy | FR-PROP-02 |
| `PATCH /rooms/{id}` | Sửa phòng | FR-PROP-02 |
| `GET, POST /properties/{id}/services` | Danh sách, tạo dịch vụ kèm giá đầu | FR-PROP-03 |
| `PATCH /services/{id}` | Đổi tên, ngừng dùng | FR-PROP-03 |
| `GET, POST /services/{id}/prices` | Lịch sử giá, thêm giá mới | FR-PROP-03, FR-PROP-04 |
| `PATCH, DELETE /prices/{id}` | Sửa, xóa giá chưa dùng | FR-PROP-03 |
| `GET /banks` | Ngân hàng và mã BIN | FR-PROP-05 |
| `GET, POST /bank-accounts` | Danh sách, thêm tài khoản | FR-PROP-05 |
| `PATCH /bank-accounts/{id}` | Sửa, ngừng dùng | FR-PROP-05 |
| `POST /bank-accounts/{id}/rotate-secret` | Tạo lại khóa webhook | FR-PROP-05 |

### 7.4 Người thuê và hợp đồng (OWNER)

| Endpoint | Việc | Yêu cầu |
| --- | --- | --- |
| `GET, POST /tenants` | Danh sách, tạo hồ sơ | FR-CONT-01 |
| `GET, PATCH /tenants/{id}` | Xem, sửa | FR-CONT-01 |
| `POST /tenants/{id}/anonymize` | Ẩn danh | FR-CONT-01 |
| `POST /tenants/{id}/invite` | Gửi lời mời | FR-AUTH-03 |
| `GET, POST /contracts` | Danh sách, `needsDecision=true` lọc hợp đồng cần quyết định; lập hợp đồng | FR-CONT-02, FR-CONT-08 |
| `POST /contracts/{id}/activate` | Nhận phòng | FR-CONT-03 |
| `GET, PATCH /contracts/{id}` | Xem, sửa khi đang thuê | FR-CONT-04 |
| `PUT, DELETE /contracts/{id}/move-out` | Ghi, xóa ngày trả phòng | FR-CONT-05 |
| `POST /contracts/{id}/settlement/preview` | Xem trước thanh lý | FR-CONT-06 |
| `POST /contracts/{id}/settlement` | Thanh lý | FR-CONT-06 |
| `POST /contracts/{id}/cancel` | Hủy hợp đồng chưa nhận phòng | FR-CONT-07 |
| `PUT /contracts/{id}/hold` | Đổi hoặc bỏ hạn giữ phòng | FR-CONT-08 |
| `GET /contracts/{id}/ledger` | Sổ tiền thừa và tiền cọc | FR-PAY-07 |
| `POST /contracts/{id}/refunds` | Ghi nhận hoàn tiền | FR-PAY-08 |

### 7.5 Chỉ số và hóa đơn (OWNER)

| Endpoint | Việc | Yêu cầu |
| --- | --- | --- |
| `GET /properties/{id}/readings?period=` | Bảng nhập của kỳ | FR-METER-01, FR-METER-03 |
| `PUT /properties/{id}/readings?period=` | Lưu nhiều dòng, kể cả thay đồng hồ | FR-METER-01, FR-METER-02 |
| `POST /properties/{id}/invoices/generate` | Tạo bản nháp còn thiếu | FR-INV-01 |
| `GET /invoices` | Lọc theo nhà trọ, kỳ, trạng thái, quá hạn, hợp đồng | FR-INV-02 |
| `GET, DELETE /invoices/{id}` | Xem; xóa bản nháp | FR-INV-02 |
| `POST /invoices/{id}/adjustments` | Thêm dòng điều chỉnh | FR-INV-02 |
| `DELETE /invoices/{id}/adjustments/{lineId}` | Xóa dòng điều chỉnh | FR-INV-02 |
| `POST /invoices/{id}/recalculate` | Tính lại bản nháp | FR-INV-02 |
| `POST /invoices/issue` | Phát hành một hoặc nhiều | FR-INV-03 |
| `POST /invoices/{id}/void` | Hủy | FR-INV-04 |
| `GET /invoices/{id}/pdf` | Xuất PDF | FR-INV-06 |

### 7.6 Thanh toán và đối soát

| Endpoint | Vai trò | Việc | Yêu cầu |
| --- | --- | --- | --- |
| `GET /invoices/{id}/qr` | OWNER | Dữ liệu QR theo FR-PAY-01; `full=true` để trả đủ tiền cọc | FR-PAY-01 |
| `POST /webhooks/sepay/{bankAccountId}` | Chữ ký HMAC | Nhận tiền vào | FR-PAY-02, FR-PAY-03 |
| `GET /bank-transactions` | OWNER | Lọc theo trạng thái, thời gian | FR-PAY-04 |
| `GET /bank-transactions/{id}/suggestions` | OWNER | Hóa đơn gợi ý | FR-PAY-04 |
| `POST /bank-transactions/{id}/match` | OWNER | Gán vào hóa đơn; `dryRun=true` để xem trước | FR-PAY-04 |
| `POST /bank-transactions/{id}/ignore` | OWNER | Bỏ qua | FR-PAY-04 |
| `POST /bank-transactions/{id}/restore` | OWNER | Khôi phục | FR-PAY-04 |
| `POST /bank-transactions/{id}/unmatch` | OWNER | Hủy khớp | FR-PAY-06 |
| `POST /invoices/{id}/payments` | OWNER | Ghi thu tay, cần `Idempotency-Key` | FR-PAY-05 |
| `POST /payments/{id}/reverse` | OWNER | Đảo khoản thu tay | FR-PAY-06 |

### 7.7 Báo cáo, nhật ký và trang người thuê

| Endpoint | Vai trò | Việc | Yêu cầu |
| --- | --- | --- | --- |
| `GET /reports/dashboard` | OWNER | Bảng điều khiển theo nhà trọ và kỳ | FR-RPT-01 |
| `GET /reports/revenue` | OWNER | Doanh thu, `format=json` hoặc `format=csv` | FR-RPT-02 |
| `GET, PUT /properties/{id}/utility-bills` | OWNER | Số tiền hóa đơn điện lực của kỳ | FR-RPT-03 |
| `GET /audit-logs` | OWNER | Nhật ký của một đối tượng | FR-AUD-01 |
| `GET /me/contracts` | TENANT | Hợp đồng của tôi | FR-INV-05 |
| `GET /me/invoices` | TENANT | Hóa đơn của tôi | FR-INV-05 |
| `GET /me/invoices/{id}` | TENANT | Chi tiết hóa đơn | FR-INV-05 |
| `GET /me/invoices/{id}/qr` | TENANT | QR để trả tiền; `full=true` để trả đủ tiền cọc | FR-PAY-01 |

### 7.8 Ví dụ

Mã định danh viết tắt để dễ đọc, thực tế là `uuid`. Số liệu lấy từ ví dụ mục 4.8 và 4.9.

Lập hợp đồng có tiền giữ chỗ, `POST /contracts`:

```json
{
  "roomId": "p102",
  "tenantId": "nguoi-thue-02",
  "occupantCount": 2,
  "startDate": "2027-03-10",
  "endDate": "2028-03-09",
  "monthlyRent": 2500000,
  "depositAmount": 2500000,
  "holdingAmount": 500000,
  "holdUntil": "2027-03-07T10:00:00+07:00",
  "forfeitOnEarlyExit": true,
  "services": [
    { "serviceId": "dien", "quantity": 1 },
    { "serviceId": "gui-xe", "quantity": 2 }
  ]
}
```

```json
{
  "id": "hd-p102",
  "status": "PENDING",
  "holdUntil": "2027-03-07T10:00:00+07:00",
  "depositInvoice": {
    "id": "p102-coc", "paymentCode": "PT87654321",
    "totalAmount": 2500000, "paidAmount": 0, "dueDate": "2027-03-10"
  }
}
```

Nhận phòng, `POST /contracts/{id}/activate`:

```json
{
  "startDate": "2027-03-10",
  "billingFrom": "2027-03-10",
  "initialReadings": [
    { "serviceId": "dien", "value": 1250 },
    { "serviceId": "nuoc", "value": 210 }
  ]
}
```

Lưu chỉ số, `PUT /properties/{id}/readings?period=2027-07`:

```json
{
  "readingDate": "2027-07-01",
  "items": [
    { "contractId": "p101", "serviceId": "dien", "value": 60,
      "replacement": { "oldFinalValue": 1550, "newStartValue": 0 } },
    { "contractId": "p101", "serviceId": "nuoc", "value": 234 },
    { "contractId": "p102", "serviceId": "dien", "value": 900 }
  ]
}
```

Trả lời 200, mỗi dòng một kết quả:

```json
{
  "results": [
    { "contractId": "p101", "serviceId": "dien", "status": "SAVED", "consumption": 86 },
    { "contractId": "p101", "serviceId": "nuoc", "status": "SAVED", "consumption": 6 },
    { "contractId": "p102", "serviceId": "dien", "status": "ERROR", "code": "READING_LOWER_THAN_PREVIOUS" }
  ]
}
```

Phát hành, `POST /invoices/issue`:

```json
{ "items": [ { "invoiceId": "p101-04", "expectedTotal": 3131200 } ] }
```

```json
{
  "results": [
    { "invoiceId": "p101-04", "status": "ISSUED", "paymentCode": "PT12345678", "dueDate": "2027-04-06" }
  ]
}
```

Xem hóa đơn, `GET /invoices/{id}` (rút gọn danh sách dòng):

```json
{
  "id": "p101-04",
  "type": "MONTHLY",
  "period": "2027-04",
  "status": "PARTIALLY_PAID",
  "overdue": false,
  "roomCode": "P101",
  "tenantName": "Người thuê mẫu",
  "issueDate": "2027-04-01",
  "dueDate": "2027-04-06",
  "paymentCode": "PT12345678",
  "totalAmount": 3131200,
  "paidAmount": 2000000,
  "remainingAmount": 1131200,
  "lines": [
    { "kind": "RENT", "description": "Tiền phòng 04/2027", "quantity": 1, "unitPrice": 2500000, "amount": 2500000 },
    { "kind": "METERED", "description": "Điện 1.250 đến 1.338", "quantity": 88, "unitPrice": 2400, "amount": 211200 }
  ],
  "payments": [
    { "method": "BANK_TRANSFER", "amount": 2000000, "paidOn": "2027-04-03", "reversed": false }
  ]
}
```

Lấy QR, `GET /invoices/{id}/qr`:

```json
{
  "payload": "00020101021238540010A00000072701240006970436011001234567890208QRIBFTTA5303704540711312005802VN62140810PT123456786304B96D",
  "bankName": "Vietcombank",
  "accountNumber": "0123456789",
  "accountHolder": "CHU TRO MAU",
  "amount": 1131200,
  "memo": "PT12345678"
}
```

Ghi thu tay, `POST /invoices/{id}/payments` với header `Idempotency-Key: <uuid>`:

```json
{ "method": "CASH", "amount": 1131200, "paidOn": "2027-04-05", "note": "Thu tại phòng" }
```

Xem trước thanh lý, `POST /contracts/{id}/settlement/preview`:

```json
{
  "finalReadings": [
    { "serviceId": "dien", "value": 190 },
    { "serviceId": "nuoc", "value": 243 }
  ],
  "charges": [ { "description": "Vệ sinh phòng", "amount": 150000 } ],
  "refundUnusedRent": true,
  "deposit": { "handling": "REFUND" }
}
```

```json
{
  "settlementTotal": 291000,
  "rentRefund": 1460646,
  "creditApplied": 1460646,
  "depositForfeited": 0,
  "depositCompensation": 0,
  "depositApplied": 1966354,
  "refundable": 533646,
  "outstanding": 0
}
```

`POST /contracts/{id}/settlement` nhận cùng nội dung, thêm `expectedRefundable` và `expectedOutstanding` lấy từ bản xem trước.

Hủy vì chủ trọ đổi ý, `POST /contracts/{id}/cancel`. Không gửi `amount` thì lấy toàn bộ số cọc đang giữ:

```json
{
  "reason": "OWNER_WITHDREW",
  "deposit": { "handling": "COMPENSATE", "amount": 500000 },
  "expectedDeposit": 500000
}
```

```json
{
  "status": "CANCELLED",
  "depositForfeited": 0,
  "depositCompensation": 500000,
  "refundable": 1000000
}
```

Mẫu lỗi:

```json
{
  "type": "about:blank",
  "title": "Số tiền vượt số còn lại",
  "status": 422,
  "detail": "Hóa đơn chỉ còn 1.131.200 đồng.",
  "code": "AMOUNT_EXCEEDS_REMAINING",
  "traceId": "4f1c2ab9"
}
```

## 8. Tích hợp thanh toán

Tiền đi theo một đường duy nhất: QR mang mã thanh toán, ngân hàng chuyển tiền, SePay báo lại kèm đúng mã đó.

### 8.1 Mã VietQR

Mỗi trường gồm mã 2 số, độ dài 2 số và giá trị, ghép theo đúng thứ tự:

| Trường | Giá trị | Ghi chú |
| --- | --- | --- |
| `00` | `01` | Phiên bản |
| `01` | `12` | QR động, có số tiền |
| `38` | Con `00` = `A000000727`; con `01` chứa `00` = mã BIN và `01` = số tài khoản; con `02` = `QRIBFTTA` | Tài khoản nhận |
| `53` | `704` | Đồng Việt Nam |
| `54` | Số tiền của QR (FR-PAY-01) | Không dấu phân cách |
| `58` | `VN` | Quốc gia |
| `62` | Con `08` = mã thanh toán | Nội dung chuyển khoản |
| `63` | CRC-16 của cả chuỗi, tính cả `6304` | Đa thức `0x1021`, giá trị đầu `0xFFFF`, 4 ký tự hex viết hoa |

Chuỗi kiểm thử với BIN `970436`, tài khoản `0123456789`, nội dung `PT12345678`:

```text
3131200 đồng
00020101021238540010A00000072701240006970436011001234567890208QRIBFTTA5303704540731312005802VN62140810PT1234567863047707

1131200 đồng
00020101021238540010A00000072701240006970436011001234567890208QRIBFTTA5303704540711312005802VN62140810PT123456786304B96D
```

Hai chuỗi này trùng với kết quả của thư viện mã mở [vietnam-qr-pay](https://github.com/xuannghia/vietnam-qr-pay). Lấy danh sách ngân hàng và mã BIN từ dữ liệu của thư viện đó (giấy phép MIT), lưu thành `banks.json`. Trước khi dùng thật, quét thử bằng ít nhất hai ứng dụng ngân hàng.

### 8.2 Webhook SePay

`POST /api/v1/webhooks/sepay/{bankAccountId}` nhận JSON với [các trường sau](https://developer.sepay.vn/en/sepay-webhooks/tich-hop-webhook):

| Trường | Kiểu | Dùng để |
| --- | --- | --- |
| `id` | Số nguyên | Khóa chống trùng (`provider_tx_id`), giữ nguyên khi gửi lại |
| `transactionDate` | `YYYY-MM-DD HH:mm:ss`, giờ Việt Nam | `transacted_at` |
| `accountNumber` | Chuỗi | Đối chiếu với tài khoản đã khai |
| `code` | Chuỗi hoặc `null` | Mã thanh toán SePay nhận ra |
| `content` | Chuỗi | Nội dung chuyển khoản gốc |
| `transferType` | `in` hoặc `out` | Chỉ xử lý `in` |
| `transferAmount` | Số nguyên dương | Số tiền |
| `referenceCode` | Chuỗi, có thể rỗng | Mã tham chiếu của ngân hàng |
| `gateway`, `subAccount`, `description` | Chuỗi | Chỉ lưu trong `raw_payload` |
| `accumulated` | Số nguyên | Số dư tài khoản: bỏ đi trước khi lưu |

*Diagram: Qua bốn câu hỏi thì tiền mới được ghi, và chỉ ghi một lần (Xử lý một webhook SePay)*

+ một giao dịch · cơ sở dữ liệu
  + Giao dịch mới?
  + Có hóa đơn khớp mã?
  + Khóa hợp đồng rồi phân bổ (highlighted) · hóa đơn có mã, nợ cũ, rồi tiền thừa
  + Trả 200 · đã xử lý từ trước, không ghi thêm
  + Lưu UNMATCHED, trả 200 · chủ trọ gán tay sau
+ SePay gửi webhook
+ Chữ ký đúng, còn hạn?
+ Tiền vào, đúng tài khoản?
+ Trả 200, success là true
+ Trả 401 · không lưu gì
+ Không lưu giao dịch · tiền ra: 200, sai tài khoản: 400
+ SePay gửi webhook → Chữ ký đúng, còn hạn?
+ Chữ ký đúng, còn hạn? → Tiền vào, đúng tài khoản?: có
+ Tiền vào, đúng tài khoản? → Giao dịch mới?: có
+ Giao dịch mới? → Có hóa đơn khớp mã?: có
+ Có hóa đơn khớp mã? → Khóa hợp đồng rồi phân bổ: có
+ Khóa hợp đồng rồi phân bổ → Trả 200, success là true: commit
+ Chữ ký đúng, còn hạn? → Trả 401: không
+ Tiền vào, đúng tài khoản? → Không lưu giao dịch: không
+ Giao dịch mới? → Trả 200: không
+ Có hóa đơn khớp mã? → Lưu UNMATCHED, trả 200: không

Xử lý theo đúng thứ tự:

1. Đọc nguyên văn thân yêu cầu dạng byte. Lớn hơn 64 KB thì trả 413.
2. Tìm tài khoản ngân hàng đang bật theo `bankAccountId`. Không có thì trả 404.
3. Kiểm tra `X-SePay-Timestamp` lệch không quá 300 giây và `X-SePay-Signature` khớp. Sai thì trả 401, không lưu gì.
4. Ghi `last_webhook_at`. `id` nhỏ hơn hoặc bằng 0 là lần gửi thử: trả thành công, không lưu giao dịch.
5. `transferType` khác `in`: trả thành công, không lưu giao dịch.
6. `accountNumber` khác tài khoản đã khai: trả 400 `BANK_ACCOUNT_MISMATCH`.
7. Mở giao dịch cơ sở dữ liệu, ghi `bank_transactions` bằng `INSERT … ON CONFLICT DO NOTHING`. Không thêm được dòng nào nghĩa là đã xử lý: trả thành công.
8. Tìm hóa đơn theo BR-14. Không thấy thì giữ `UNMATCHED` và commit.
9. Thấy thì khóa hợp đồng, phân bổ theo BR-15, chuyển giao dịch sang `MATCHED`, xếp email biên nhận, ghi nhật ký và commit.
10. Trả HTTP 200 với thân đúng bằng `{"success": true}`.

Lỗi ngoài dự kiến thì rollback toàn bộ và trả 500 để SePay gửi lại. SePay khuyên trả lời ngay rồi xử lý sau; ở đây xử lý đồng bộ được vì chỉ có vài câu lệnh trong một cơ sở dữ liệu. Sau này cần gọi dịch vụ khác thì chuyển sang hàng đợi.

Công thức [chữ ký](https://developer.sepay.vn/en/sepay-webhooks/xac-thuc):

```text
expected = "sha256=" + hex(HMAC_SHA256(secret, timestamp + "." + rawBody))
```

So sánh bằng hàm thời gian hằng, ví dụ `MessageDigest.isEqual`. Không đọc JSON rồi ghép lại trước khi kiểm tra chữ ký.

Dữ liệu kiểm thử (thân yêu cầu là một dòng, 286 byte):

```text
secret
sepay-test-secret

timestamp
1806717605

rawBody
{"id":100001,"gateway":"Vietcombank","transactionDate":"2027-04-03 09:00:00","accountNumber":"0123456789","subAccount":"","code":"PT12345678","content":"PT12345678 thanh toan","transferType":"in","description":"","transferAmount":2000000,"accumulated":0,"referenceCode":"FT27093000001"}

X-SePay-Signature
sha256=36bc7b806043812c7ac77139b0f646be2b934e598e5fc5a26c8f0aeb754af968
```

### 8.3 Cấu hình SePay

Chủ trọ làm một lần cho mỗi tài khoản ngân hàng:

1. Liên kết tài khoản ngân hàng trên SePay. Nên dùng tài khoản riêng cho tiền trọ, vì mọi khoản tiền vào đều được gửi sang hệ thống.
2. Đặt [cấu trúc mã thanh toán](https://developer.sepay.vn/en/sepay-webhooks/cau-hinh-ma-thanh-toan): tiền tố `PT`, hậu tố tối thiểu 8 và tối đa 8 ký tự, kiểu số nguyên.
3. Tạo webhook với địa chỉ và khóa bí mật do QLPT cấp: sự kiện tiền vào, nội dung JSON, xác thực HMAC-SHA256, bật tự gửi lại khi máy chủ lỗi.
4. Tắt tùy chọn bỏ qua giao dịch thiếu mã thanh toán, để khoản chuyển quên ghi nội dung vẫn vào danh sách chưa khớp.
5. Gửi thử. Màn hình tài khoản ngân hàng của QLPT phải hiện thời điểm nhận webhook.

### 8.4 Khi máy chủ lỗi hoặc ngừng

SePay gửi [tối đa 8 lần trong khoảng 33 phút](https://developer.sepay.vn/en/sepay-webhooks/xu-ly-loi), các lần sau cách lần trước 1, 1, 2, 3, 5, 8 và 13 phút. Ngừng lâu hơn thì chủ trọ vào trang quản lý SePay và phát lại (Replay) các giao dịch lỗi. Nhờ BR-21, phát lại nhiều lần vẫn an toàn. Sau lần ngừng dài, khởi động với `SCHEDULER_ENABLED=false`, phát lại xong rồi mới bật, để hợp đồng đã chuyển cọc không bị tự hủy (BR-26).

Webhook có thể đến không theo thứ tự, nên mọi danh sách giao dịch sắp theo `transacted_at`, không theo lúc nhận.

### 8.5 Cách thử

- Trên máy cá nhân: `scripts/send-webhook.sh <mã> <số tiền>` tự ký và gửi vào localhost.
- Với [chế độ thử của SePay](https://developer.sepay.vn/en/sepay-webhooks/test-mode/so-sanh-voi-live): dữ liệu giả lập, cùng định dạng payload. Địa chỉ nhận phải công khai, nên dùng máy chủ staging hoặc đường hầm như Cloudflare Tunnel.
- Trước khi dùng thật: chuyển một khoản nhỏ từ tài khoản thật và kiểm tra phí dịch vụ của SePay.

## 9. Giao diện người dùng

### 9.1 Nguyên tắc

- Thiết kế cho điện thoại trước (rộng 360 px), dùng tốt trên máy tính.
- Tiền hiện dạng `1.131.200 ₫`, ngày dạng `03/04/2027`.
- Mỗi màn hình có đủ bốn trạng thái: đang tải, trống, lỗi, có dữ liệu. Trạng thái trống nói rõ việc cần làm tiếp.
- Thao tác tiền (phát hành, hủy, thu tay, đảo, khớp, thanh lý) luôn có bước xác nhận ghi rõ phòng, số tiền và hậu quả.
- Nút gửi bị khóa trong lúc chờ. Lỗi từ máy chủ hiện `title`, `detail` và `traceId`.

### 9.2 Danh sách màn hình

| Đường dẫn | Vai trò | Nội dung | Yêu cầu |
| --- | --- | --- | --- |
| `/login`, `/register`, `/invite/:token`, `/reset-password/:token` | Công khai | Đăng nhập, đăng ký, nhận lời mời, đặt lại mật khẩu | FR-AUTH-01, FR-AUTH-02, FR-AUTH-03, FR-AUTH-05 |
| `/` | OWNER | Bảng điều khiển: số tổng và danh sách cần xử lý | FR-RPT-01 |
| `/properties`, `/properties/:id` | OWNER | Phòng, dịch vụ và giá, cài đặt | FR-PROP-01 đến FR-PROP-04 |
| `/bank-accounts` | OWNER | Tài khoản, hướng dẫn SePay, lần nhận webhook gần nhất | FR-PROP-05 |
| `/tenants`, `/tenants/:id` | OWNER | Hồ sơ, lời mời, ẩn danh | FR-CONT-01, FR-AUTH-03 |
| `/contracts`, `/contracts/new`, `/contracts/:id` | OWNER | Thông tin, hóa đơn, sổ tiền, nhật ký | FR-CONT-02 đến FR-CONT-05, FR-CONT-07, FR-CONT-08, FR-PAY-07, FR-PAY-08, FR-AUD-01 |
| `/contracts/:id/settlement` | OWNER | Thanh lý ba bước | FR-CONT-06 |
| `/readings` | OWNER | Bảng nhập chỉ số | FR-METER-01 đến FR-METER-03 |
| `/invoices`, `/invoices/:id` | OWNER | Danh sách, chi tiết, phát hành hàng loạt, thu tay | FR-INV-01 đến FR-INV-04, FR-INV-06, FR-PAY-05, FR-PAY-06 |
| `/transactions` | OWNER | Giao dịch chưa khớp và đã xử lý | FR-PAY-04, FR-PAY-06 |
| `/reports` | OWNER | Doanh thu, đối chiếu tiền điện | FR-RPT-02, FR-RPT-03 |
| `/my`, `/my/invoices/:id` | TENANT | Hóa đơn cần trả, QR, lịch sử | FR-INV-05, FR-PAY-01 |

### 9.3 Màn hình cần làm kỹ

**Nhập chỉ số (`/readings`)**

- Chọn nhà trọ và kỳ, mặc định là kỳ hiện tại.
- Mỗi dòng có mã phòng, chỉ số trước, ô nhập, sản lượng và cảnh báo. Enter chuyển xuống phòng kế tiếp trong cùng cột; điện thoại mở sẵn bàn phím số.
- Mất mạng thì giữ số đang gõ trên trình duyệt và báo rõ là chưa lưu.
- Cuối màn hình luôn hiện số phòng đã nhập trên tổng số và nút Lưu.

**Hóa đơn của người thuê (`/my/invoices/:id`)**

- Đầu trang là số tiền còn lại, hạn trả và trạng thái.
- Tiếp theo là QR, nút lưu ảnh QR và thông tin chuyển khoản có nút sao chép. Nút lưu ảnh là bắt buộc, vì trên điện thoại người thuê không quét được màn hình của chính mình.
- Dưới cùng là các dòng tiền và các khoản đã trả.
- Riêng hóa đơn cọc chưa đủ tiền giữ chỗ: đầu trang là tiền giữ chỗ và hạn giữ phòng, kèm nút chuyển sang QR trả đủ tiền cọc.

**Giao dịch chưa khớp (`/transactions`)**

- Mỗi dòng có thời gian, số tiền, nội dung gốc và gợi ý tốt nhất.
- Chọn một dòng để tìm hóa đơn theo phòng, xem trước cách phân bổ rồi xác nhận.

**Thanh lý (`/contracts/:id/settlement`)**

- Ba bước: chỉ số cuối và phí, xem trước, xác nhận.
- Bản xem trước trình bày như bảng cuối mục 4.8. Dòng cuối nổi bật: “Phải hoàn cho người thuê” hoặc “Người thuê còn nợ”.
- Trả phòng trước hạn thì bước đầu có thêm lựa chọn xử lý tiền cọc, chỉ hiện những cách hợp lệ theo BR-27.

**Hủy hợp đồng chưa nhận phòng (`/contracts/:id`)**

- Hỏi bên nào đổi ý trước, rồi chọn sẵn cách xử lý và số tiền cọc theo BR-27.
- Trước khi xác nhận, hiện một câu chốt, ví dụ: “Bạn phải trả khách 1.000.000 ₫, gồm 500.000 ₫ tiền cọc và 500.000 ₫ tiền đền”.

## 10. Yêu cầu phi chức năng

Mỗi yêu cầu đều kèm cách đo. Con số hiệu năng là mục tiêu của phiên bản 1, đo trên máy 2 vCPU và 4 GB bộ nhớ.

| Mã | Yêu cầu | Cách đo |
| --- | --- | --- |
| NFR-SEC-01 | Mật khẩu băm bằng Argon2id hoặc BCrypt (cost từ 12) | Đọc code, test |
| NFR-SEC-02 | Mọi endpoint đều đòi đăng nhập, trừ nhóm công khai và webhook | Test quét toàn bộ endpoint không có token, phải trả 401 |
| NFR-SEC-03 | Chủ trọ không đọc hay sửa được dữ liệu của chủ trọ khác | AT-01 cho mọi endpoint có `{id}` |
| NFR-SEC-04 | Khóa webhook và số giấy tờ mã hóa AES-256-GCM, khóa lấy từ biến môi trường | Đọc cột trong cơ sở dữ liệu, không thấy bản rõ |
| NFR-SEC-05 | Cookie refresh có `HttpOnly`, `Secure`, `SameSite=Strict`; môi trường thật chỉ chạy HTTPS; CORS chỉ mở cho miền giao diện | Test header |
| NFR-SEC-06 | Không có bí mật trong kho mã | CI quét bằng gitleaks |
| NFR-PRI-01 | Chỉ thu thập các trường trong bảng `tenants`; khi xin đồng ý phải nêu mục đích lưu | Kiểm màn hình hồ sơ |
| NFR-PRI-02 | Đáp ứng yêu cầu xóa dữ liệu của người thuê bằng chức năng ẩn danh | AT-34 |
| NFR-PRI-03 | Log và nhật ký không chứa số giấy tờ, token, khóa bí mật, số dư tài khoản | Test tìm chuỗi nhạy cảm trong log |
| NFR-PRI-04 | Bản demo công khai chỉ dùng dữ liệu giả | Kiểm dữ liệu mẫu |
| NFR-PER-01 | P95 dưới 300 ms cho endpoint danh sách với 1.000 phòng và 24.000 hóa đơn | k6, 20 người dùng đồng thời |
| NFR-PER-02 | Tạo bản nháp cho 1.000 hợp đồng dưới 30 giây | Đo việc nền |
| NFR-PER-03 | Webhook P95 dưới 500 ms | k6 với webhook đã ký |
| NFR-REL-01 | Không mất, không ghi trùng tiền khi webhook lặp, đến đồng thời hoặc máy chủ bị tắt giữa chừng | AT-10, AT-23, AT-24 và truy vấn toàn vẹn |
| NFR-REL-02 | Mỗi thao tác tiền nằm trọn trong một giao dịch cơ sở dữ liệu | Test gây lỗi giữa chừng, dữ liệu phải nguyên vẹn |
| NFR-REL-03 | Sao lưu cơ sở dữ liệu hằng ngày, giữ 14 bản | Khôi phục thử thành công trước khi dùng thật |
| NFR-OPS-01 | Log dạng JSON có `traceId`; `/actuator/health` báo trạng thái cơ sở dữ liệu | Kiểm tay |
| NFR-OPS-02 | `docker compose up` chạy được toàn bộ trên máy mới | Chạy thử trên máy sạch |
| NFR-OPS-03 | Lấy giờ qua `Clock`, múi giờ nghiệp vụ cố định `Asia/Ho_Chi_Minh` | Test với máy chủ đặt múi giờ UTC |
| NFR-MNT-01 | Độ phủ dòng từ 90% cho `billing/calc`, từ 80% cho `payment` | JaCoCo trong CI |
| NFR-MNT-02 | CI chạy định dạng, lint, test và build; nhánh chính luôn xanh | GitHub Actions |
| NFR-UX-01 | Nhập chỉ số điện nước cho 20 phòng dưới 3 phút trên điện thoại | Đo với chủ trọ thật |
| NFR-UX-02 | Dùng được bằng bàn phím, mọi ô nhập có nhãn, tương phản đạt WCAG 2.2 mức AA | axe trong test đầu cuối |

## 11. Kiểm chứng và nghiệm thu

Phiên bản 1 đạt khi mọi ca nghiệm thu ở 11.2 đạt và bảy truy vấn ở 11.3 đều trả 0 dòng.

### 11.1 Các tầng kiểm thử

| Tầng | Phạm vi | Công cụ |
| --- | --- | --- |
| Unit | `billing/calc`, tách mã thanh toán, chuỗi VietQR, chữ ký webhook | JUnit |
| Tích hợp | Service với PostgreSQL thật, gồm cả test chạy đồng thời | Testcontainers |
| API | Phân quyền, mã lỗi, định dạng dữ liệu | MockMvc |
| Đầu cuối | UC-01 đến UC-05 trên trình duyệt | Playwright |

Sau mỗi test tích hợp có ghi tiền, chạy bảy truy vấn toàn vẹn. Không thay PostgreSQL bằng cơ sở dữ liệu trong bộ nhớ, vì quy tắc dựa vào khóa và ràng buộc của PostgreSQL.

### 11.2 Ca nghiệm thu

| Mã | Tình huống | Kết quả mong đợi | Nguồn |
| --- | --- | --- | --- |
| AT-01 | Chủ trọ B, rồi người thuê khác, gọi mọi endpoint có `{id}` bằng định danh của chủ trọ A | 404, dữ liệu không đổi | FR-AUTH-04 |
| AT-02 | Dùng lại refresh token đã dùng | 401, cả chuỗi token bị thu hồi | FR-AUTH-02 |
| AT-03 | Dùng lời mời lần hai, hoặc sau 72 giờ | `TOKEN_INVALID` | FR-AUTH-03 |
| AT-04 | Nhận phòng khi hóa đơn cọc chưa trả đủ | `DEPOSIT_NOT_PAID` | FR-CONT-03 |
| AT-05 | Nhận phòng 10/03, ngày chốt 1 | Kỳ 03 là 2.008.387, không có điện nước | BR-02, BR-03, BR-04 |
| AT-06 | Chốt 01/04 với điện 1.338, nước 216 | Kỳ 04 là 3.131.200, hạn 06/04 | BR-01, BR-07, BR-09 |
| AT-07 | Phát hành khi thiếu chỉ số | `READING_MISSING` | BR-10 |
| AT-08 | Tạo hóa đơn kỳ cùng lúc từ 10 luồng | Đúng 1 bản nháp | BR-21 |
| AT-09 | Đổi tiền phòng sau khi mở bản nháp rồi bấm phát hành | `DRAFT_CHANGED`, bản nháp mang số mới, chưa phát hành | BR-10 |
| AT-10 | Gửi lại cùng một webhook 3 lần, rồi 20 lần song song | Ghi nhận đúng 1 lần, lần nào cũng trả 200 | BR-21 |
| AT-11 | Chuyển 2.000.000 cho hóa đơn 3.131.200 | `PARTIALLY_PAID`, QR mới mang 1.131.200 | BR-15, FR-PAY-01 |
| AT-12 | Chuyển tiếp 1.500.000 | `PAID`, tiền thừa 368.800 | BR-15 |
| AT-13 | Phát hành kỳ sau khi có tiền thừa 368.800 | Tổng 3.140.800, còn 2.772.000 | BR-16 |
| AT-14 | Hủy hóa đơn đã trừ tiền thừa | Tiền thừa trở về 368.800, lập lại được | BR-12 |
| AT-15 | Chuyển 5.000.000 với mã kỳ 06 khi kỳ 05 còn nợ | Kỳ 06 đủ, kỳ 05 nhận 1.854.400 | BR-15 |
| AT-16 | Nội dung chuyển khoản không có mã | `UNMATCHED`; gán tay thì phân bổ như BR-15 | BR-14, FR-PAY-04 |
| AT-17 | Hủy khớp giao dịch có tiền thừa đã trừ vào kỳ sau | `CREDIT_ALREADY_USED` | BR-18 |
| AT-18 | Thay đồng hồ: trước 1.524, cũ 1.550, mới 0, đang chỉ 60 | 86 kWh | BR-05 |
| AT-19 | Bấm “Đã thu” hai lần với cùng `Idempotency-Key` | Một khoản trả | FR-PAY-05 |
| AT-20 | Đảo khoản thu tay | Hóa đơn về `ISSUED`, khoản cũ còn lý do đảo | BR-18 |
| AT-21 | Webhook sai chữ ký, hoặc lệch quá 300 giây | 401, không lưu gì | Mục 8.2 |
| AT-22 | Webhook có `id` bằng 0, hoặc `transferType` là `out` | 200, không lưu giao dịch | Mục 8.2 |
| AT-23 | Hóa đơn 2.030.000 đã trả 500.000, nhận song song 20 giao dịch khác nhau, mỗi giao dịch 100.000 | `PAID`, tiền thừa 470.000 | BR-22 |
| AT-24 | Webhook và thu tay cho cùng hóa đơn, cùng lúc | Đã trả không vượt tổng hóa đơn, truy vấn toàn vẹn sạch | BR-22 |
| AT-25 | Thanh lý theo ví dụ 4.8 | Phải hoàn 533.646 | BR-20 |
| AT-26 | Có tiền vào giữa lúc xem trước và xác nhận thanh lý | `SETTLEMENT_CHANGED` | FR-CONT-06 |
| AT-27 | Ngày chốt 25, nhận phòng 03/05, máy chủ nghỉ đến 26/07 | Lần chạy sau tạo đủ kỳ 06 và 07, không trùng kỳ 05 | FR-INV-01 |
| AT-28 | Ngày chốt 25, trả phòng 15/08, tiền phòng 2.000.000, rác 30.000, điện 60 kWh × 2.300 | Hóa đơn thanh lý 967.742 + 14.516 + 138.000 = 1.120.258 | BR-20 |
| AT-29 | Hủy hợp đồng đã nhận cọc, chọn `FORFEIT` rồi `REFUND` | Cọc đang giữ về 0; hoặc giữ nguyên, chờ ghi nhận hoàn | FR-CONT-07 |
| AT-30 | 88 kWh giá bậc thang với 1, 2 và 4 người | 214.722; 182.032; 167.288 | BR-08 |
| AT-31 | Đổi giá điện ngày 15/04 | Chốt 01/05 tính giá cũ, chốt 01/06 tính giá mới | BR-06 |
| AT-32 | Chạy việc nhắc nợ hai lần trong ngày | Mỗi loại một email; hóa đơn đã `PAID` thì không gửi | BR-23 |
| AT-33 | Tổng tiền điện thu 2.150.000, hóa đơn điện lực 2.000.000 | Cảnh báo vượt 150.000 | BR-24 |
| AT-34 | Ẩn danh người thuê đã kết thúc hợp đồng | Không còn tên, điện thoại, email, số giấy tờ; hóa đơn còn nguyên | FR-CONT-01 |
| AT-35 | Sửa dòng của hóa đơn đã phát hành bằng SQL | Cơ sở dữ liệu báo `INVOICE_NOT_DRAFT` | BR-12, phụ lục A |
| AT-36 | Cọc 2.500.000, giữ chỗ 500.000: xem QR, chuyển 500.000 rồi xem lại | QR đầu mang 500.000, với `full=true` mang 2.500.000. Chuyển xong: `PARTIALLY_PAID`, phòng “đã cọc”, QR mang 2.000.000 | BR-26, FR-PAY-01 |
| AT-37 | Hạn giữ phòng 10:00, chưa có khoản trả nào; chạy việc tự hủy lúc 11:00, 11:01 rồi chạy lại | 11:00 chưa hủy. 11:01 `CANCELLED` với `HOLD_EXPIRED`, hóa đơn cọc `VOID`, phòng trống. Chạy lại không gửi thêm email | BR-26, FR-CONT-08 |
| AT-38 | Quá hạn giữ phòng nhưng đã trả một phần, có khoản trả đã đảo, có giao dịch chưa khớp đúng số tiền, hoặc nhà trọ không nhận webhook nào trong 30 ngày qua | Không hủy hợp đồng nào; cả bốn nằm trong danh sách cần quyết định | BR-26, FR-CONT-08 |
| AT-39 | Webhook tiền cọc và việc tự hủy chạy cùng lúc trên 60 hợp đồng | Mỗi hợp đồng hoặc còn `PENDING` và đã ghi tiền, hoặc `CANCELLED` và tiền nằm ở `UNMATCHED`; truy vấn toàn vẹn sạch | BR-22, BR-26 |
| AT-40 | Đã nhận 500.000 tiền mặt, chủ trọ đổi ý, chọn `COMPENSATE` | Phải trả khách 1.000.000; đảo khoản cọc đó thì trả `DEPOSIT_ALREADY_USED` | BR-18, BR-27, FR-CONT-07 |
| AT-41 | Khách trả thêm tiền cọc sau khi chủ trọ mở màn hình hủy | `DEPOSIT_CHANGED`, hợp đồng vẫn `PENDING` | FR-CONT-07 |
| AT-42 | Như AT-25, hợp đồng hết hạn 09/03/2028 và có điều khoản mất cọc, chọn `FORFEIT` | Cọc về 0, khách còn nợ 1.966.354. Không có điều khoản hoặc trả đúng hạn thì trả `DEPOSIT_HANDLING_NOT_ALLOWED` | BR-20, BR-27 |
| AT-43 | Như AT-42 nhưng chủ trọ lấy lại phòng, chọn `COMPENSATE` | Phải trả khách 3.033.646, khách không còn nợ | BR-20, BR-27 |

### 11.3 Truy vấn toàn vẹn

Mỗi truy vấn phải luôn trả 0 dòng. Chạy sau test tích hợp và mỗi đêm ở môi trường thật; có dòng nào thì ghi log mức ERROR.

```sql
-- IQ-1: tổng hóa đơn bằng tổng các dòng
SELECT i.id FROM invoices i LEFT JOIN invoice_lines l ON l.invoice_id = i.id
GROUP BY i.id HAVING i.total_amount <> COALESCE(SUM(l.amount), 0);

-- IQ-2: số đã trả bằng tổng các khoản thanh toán còn hiệu lực
SELECT i.id FROM invoices i LEFT JOIN payments p ON p.invoice_id = i.id AND p.reversed_at IS NULL
GROUP BY i.id HAVING i.paid_amount <> COALESCE(SUM(p.amount), 0);

-- IQ-3: giao dịch đã khớp được phân bổ hết; chưa khớp hoặc bỏ qua thì chưa phân bổ đồng nào
SELECT t.id FROM bank_transactions t
CROSS JOIN LATERAL (SELECT
  COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.bank_transaction_id = t.id AND p.reversed_at IS NULL), 0)
+ COALESCE((SELECT SUM(e.amount) FROM ledger_entries e WHERE e.bank_transaction_id = t.id AND e.bucket = 'CREDIT'), 0)
  AS allocated) a
WHERE a.allocated <> CASE WHEN t.status = 'MATCHED' THEN t.amount ELSE 0 END;

-- IQ-4: số dư tiền thừa và tiền cọc không âm
SELECT contract_id, bucket FROM ledger_entries GROUP BY contract_id, bucket HAVING SUM(amount) < 0;

-- IQ-5: khoản trả bằng tiền thừa hoặc tiền cọc khớp với sổ
SELECT c.id FROM contracts c
WHERE COALESCE((SELECT SUM(p.amount) FROM payments p JOIN invoices i ON i.id = p.invoice_id
                WHERE i.contract_id = c.id AND p.method = 'CREDIT' AND p.reversed_at IS NULL), 0)
   <> -COALESCE((SELECT SUM(e.amount) FROM ledger_entries e
                 WHERE e.contract_id = c.id AND e.reason IN ('CREDIT_APPLIED','CREDIT_RESTORED')), 0)
   OR COALESCE((SELECT SUM(p.amount) FROM payments p JOIN invoices i ON i.id = p.invoice_id
                WHERE i.contract_id = c.id AND p.method = 'DEPOSIT' AND p.reversed_at IS NULL), 0)
   <> -COALESCE((SELECT SUM(e.amount) FROM ledger_entries e
                 WHERE e.contract_id = c.id AND e.reason = 'DEPOSIT_APPLIED'), 0);

-- IQ-6: tiền trả cho hóa đơn cọc bằng tiền cọc đã ghi sổ
SELECT c.id FROM contracts c
WHERE COALESCE((SELECT SUM(p.amount) FROM payments p JOIN invoices i ON i.id = p.invoice_id
                WHERE i.contract_id = c.id AND i.type = 'DEPOSIT' AND p.reversed_at IS NULL), 0)
   <> COALESCE((SELECT SUM(e.amount) FROM ledger_entries e
                WHERE e.contract_id = c.id AND e.reason IN ('DEPOSIT_RECEIVED','DEPOSIT_REVERSED')), 0);

-- IQ-7: hợp đồng tự hủy chưa từng nhận tiền; mất cọc và đền cọc chỉ có ở hợp đồng đã đóng
SELECT c.id FROM contracts c
WHERE (c.cancel_reason = 'HOLD_EXPIRED' AND EXISTS (
         SELECT 1 FROM payments p JOIN invoices i ON i.id = p.invoice_id WHERE i.contract_id = c.id))
   OR (c.status IN ('PENDING','ACTIVE') AND EXISTS (
         SELECT 1 FROM ledger_entries e
         WHERE e.contract_id = c.id AND e.reason IN ('DEPOSIT_FORFEITED','DEPOSIT_COMPENSATION')));
```

### 11.4 Ma trận truy vết

| Yêu cầu | Quy tắc | Kiểm chứng | Giai đoạn |
| --- | --- | --- | --- |
| FR-AUTH-01 |  | Test API, `EMAIL_TAKEN` | P1 |
| FR-AUTH-02 |  | AT-02 | P1 |
| FR-AUTH-03 |  | AT-03 | P1 |
| FR-AUTH-04 |  | AT-01 | P1 |
| FR-AUTH-05 |  | Test API | P1 |
| FR-PROP-01 |  | Test API, `HAS_OPEN_CONTRACT` | P2 |
| FR-PROP-02 | BR-26 | Test API, `ROOM_IN_MAINTENANCE` | P2, chờ cọc và đã cọc ở P5 |
| FR-PROP-03 | BR-06, BR-07, BR-09 | AT-31, `PRICE_IN_USE` | P2 |
| FR-PROP-04 | BR-08, BR-24 | AT-30 | P2 nhập giá, P3 tính tiền |
| FR-PROP-05 |  | AT-21, gửi thử theo 8.3 | P2 |
| FR-CONT-01 |  | AT-34 | P2, ẩn danh ở P8 |
| FR-CONT-02 | BR-10, BR-26 | Test API, `ROOM_OCCUPIED`, `ROOM_RESERVED` | P4, hóa đơn cọc ở P5 |
| FR-CONT-03 | BR-02, BR-03 | AT-04, AT-05 | P4, kiểm cọc và bản nháp ở P5 |
| FR-CONT-04 |  | AT-09 | P4 |
| FR-CONT-05 | BR-03 | AT-28 | P4 |
| FR-CONT-06 | BR-20, BR-27 | AT-25, AT-26, AT-28, AT-42, AT-43 | P7 |
| FR-CONT-07 | BR-17, BR-19, BR-27 | AT-29, AT-40, AT-41 | P5 |
| FR-CONT-08 | BR-22, BR-26 | AT-37, AT-38, AT-39 | P5, phần giao dịch ngân hàng ở P6 |
| FR-METER-01 | BR-02, BR-05 | AT-07, `READING_LOCKED` | P4 |
| FR-METER-02 | BR-05 | AT-18 | P4 |
| FR-METER-03 |  | Test API | P4 |
| FR-INV-01 | BR-01, BR-02, BR-21 | AT-08, AT-27 | P5 |
| FR-INV-02 | BR-04, BR-10 | AT-09 | P5 |
| FR-INV-03 | BR-10, BR-13, BR-16 | AT-06, AT-07, AT-09, AT-13 | P5 |
| FR-INV-04 | BR-12 | AT-14, AT-35 | P5 |
| FR-INV-05 | BR-11 | AT-01 | P5 |
| FR-INV-06 |  | Kiểm tay | P8 |
| FR-PAY-01 | BR-26 | AT-11, AT-36 | P6 |
| FR-PAY-02 | BR-21 | AT-10, AT-21, AT-22 | P6 |
| FR-PAY-03 | BR-14, BR-15, BR-22 | AT-11, AT-12, AT-15, AT-23, AT-24 | P6 |
| FR-PAY-04 | BR-14, BR-15 | AT-16 | P6 |
| FR-PAY-05 | BR-21, BR-22 | AT-19 | P5 |
| FR-PAY-06 | BR-18 | AT-17, AT-20, AT-40 | P5 đảo khoản thu, P6 hủy khớp |
| FR-PAY-07 | BR-16, BR-17, BR-19 | AT-12, AT-13, AT-14 | P5 |
| FR-PAY-08 | BR-19 | AT-25, `REFUND_EXCEEDS_BALANCE` | P7 |
| FR-NOTI-01 |  | Test hàng đợi và thử lại | P8 |
| FR-NOTI-02 | BR-23 | AT-32 | P8 |
| FR-RPT-01 | BR-11, BR-25, BR-26 | So với truy vấn SQL độc lập | P8 |
| FR-RPT-02 | BR-25 | So với truy vấn SQL độc lập | P8 |
| FR-RPT-03 | BR-24 | AT-33 | P8 |
| FR-AUD-01 |  | Mỗi hành động trong danh sách sinh đúng một dòng | Ghi từ P2, màn hình ở P8 |

## 12. Hướng dẫn thực hiện cho Claude

Làm mười giai đoạn P0 đến P9 theo thứ tự, mỗi giai đoạn xong phải chạy được và được duyệt rồi mới sang giai đoạn sau.

### 12.1 Cách làm việc

- Mỗi giai đoạn một nhánh, một pull request. Không làm trước việc của giai đoạn sau.
- Đầu giai đoạn: đọc các mục ở cột “Đọc trước”, liệt kê việc sẽ làm và chỗ còn vướng, rồi mới viết code.
- Viết test trước cho mọi quy tắc ở mục 4, dùng đúng con số trong ví dụ.
- Mỗi giai đoạn làm cả máy chủ lẫn màn hình tương ứng ở mục 9.
- Ghi nhật ký (FR-AUD-01) ngay từ P2. Từ P5, email chỉ cần ghi vào bảng `notifications`; P8 mới gửi thật.
- Tài liệu chưa nói tới: chọn cách đơn giản nhất không làm sai số tiền, ghi vào `docs/decisions.md` và nêu ở cuối giai đoạn. Phải dừng lại hỏi khi lựa chọn ảnh hưởng tới số tiền, dữ liệu cá nhân hoặc lược đồ.
- Không tự thêm tính năng, bảng, trạng thái hay thư viện ngoài tài liệu.
- Cuối giai đoạn: chạy toàn bộ test, dán kết quả thật, liệt kê yêu cầu đã xong và chưa xong. Còn test đỏ hoặc bị bỏ qua thì không báo xong.
- Viết `docs/walkthrough/P<n>.md` giải thích luồng chính và lý do thiết kế của giai đoạn, đủ để chủ dự án tự trình bày lại.

### 12.2 Các giai đoạn

| Giai đoạn | Làm gì | Đọc trước | Xong khi |
| --- | --- | --- | --- |
| P0 Khung dự án | Kho mã, Docker Compose, Spring Boot, Flyway, React, CI, định dạng lỗi, `Clock`, health | 2.3, 2.4, 7.1, phụ lục A và D | Một lệnh chạy cả hệ thống; migration chạy trên cơ sở dữ liệu trống; CI xanh |
| P1 Tài khoản | FR-AUTH-01 đến FR-AUTH-05, khung test cô lập dữ liệu dùng cho mọi giai đoạn sau | 3.1, 7.2, 10 | AT-01, AT-02, AT-03 |
| P2 Danh mục | FR-PROP-01 đến FR-PROP-05, FR-CONT-01 | 3.2, 3.3, 7.3, 8.3 | Tạo được nhà trọ, phòng, dịch vụ, giá và người thuê của phụ lục C qua API |
| P3 Lõi tính tiền | Hàm thuần cho BR-03 đến BR-09 và chuỗi VietQR, chưa đụng cơ sở dữ liệu | 4.1, 4.2, 8.1 | Mọi ví dụ số ở 4.1, 4.2, 8.1 thành unit test và đạt; AT-18, AT-30, AT-31 |
| P4 Hợp đồng và chỉ số | FR-CONT-02 đến FR-CONT-05 (chưa có hóa đơn), FR-METER-01 đến FR-METER-03 | 3.3, 3.4, 6 | Lập hợp đồng, nhận phòng, nhập chỉ số cả nhà trọ, thay đồng hồ; mọi mã lỗi của các yêu cầu trong giai đoạn này có test |
| P5 Hóa đơn và sổ tiền | FR-INV-01 đến FR-INV-05, FR-CONT-07, FR-CONT-08, FR-PAY-05 đến FR-PAY-07, nối hóa đơn cọc và bản nháp vào FR-CONT-02, FR-CONT-03 | 3.3, 3.5, 4.3, 4.4, 4.6, 4.9 | AT-04 đến AT-09, AT-13, AT-14, AT-19, AT-20, AT-27, AT-29, AT-35, AT-37, AT-40, AT-41 |
| P6 Đối soát | FR-PAY-01 đến FR-PAY-04, hủy khớp của FR-PAY-06, phần giao dịch ngân hàng của FR-CONT-08 | 3.6, 4.4, 4.6, 4.9, 8 | AT-10 đến AT-12, AT-15 đến AT-17, AT-21 đến AT-24, AT-36, AT-38, AT-39 |
| P7 Thanh lý | FR-CONT-06, FR-PAY-08 | 4.5, 4.8, 4.9 | AT-25, AT-26, AT-28, AT-42, AT-43 |
| P8 Thông báo và báo cáo | FR-NOTI-01, FR-NOTI-02, FR-RPT-01 đến FR-RPT-03, màn hình nhật ký (FR-AUD-01), ẩn danh (FR-CONT-01), FR-INV-06 | 3.7, 3.8, 4.7 | AT-32, AT-33, AT-34 |
| P9 Hoàn thiện | Test đầu cuối UC-01 đến UC-05, đo hiệu năng, sao lưu, triển khai, dữ liệu demo, README | 5, 9, 10, phụ lục C | Mọi AT đạt, mọi NFR có số đo, có địa chỉ chạy thử |

### 12.3 Nội dung `CLAUDE.md`

```plain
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
```

### 12.4 Câu lệnh mở đầu

Xuất tài liệu này ra Markdown, lưu thành `docs/SRS.md`, rồi gửi Claude:

```text
Đọc docs/SRS.md, bắt đầu từ mục 12. Đây là đặc tả duy nhất của dự án.
Làm giai đoạn P0 và chỉ P0.
Trước khi viết code, tóm tắt tối đa 10 dòng những việc sẽ làm và nêu chỗ nào trong đặc tả mâu thuẫn hoặc chưa rõ.
Sau đó thực hiện, chạy mọi kiểm tra ở cột "Xong khi", dán kết quả thật rồi dừng lại chờ duyệt.
```

Từ giai đoạn thứ hai, thay số cho đúng:

```text
P0 đã được duyệt. Làm giai đoạn P1 theo mục 12.2.
Đọc lại các mục ở cột "Đọc trước". Viết test từ các ví dụ số trước, rồi mới viết code.
Xong thì chạy toàn bộ test và bảy truy vấn ở mục 11.3, báo từng ca nghiệm thu đạt hay chưa, rồi dừng lại.
```

## Phụ lục A. Lược đồ cơ sở dữ liệu

Lưu nguyên văn thành `V1__init.sql`. Lược đồ này đã chạy thử trên PostgreSQL 19.

```sql
-- QLPT, lược đồ phiên bản 1 (PostgreSQL 17 trở lên)

CREATE TABLE users (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  role          text NOT NULL CHECK (role IN ('OWNER','TENANT')),
  email         text NOT NULL,
  password_hash text NOT NULL,
  full_name     text NOT NULL,
  phone         text,
  status        text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','LOCKED')),
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));

CREATE TABLE refresh_tokens (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id    uuid NOT NULL REFERENCES users(id),
  family_id  uuid NOT NULL,
  token_hash text NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL,
  used_at    timestamptz,
  revoked_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_family ON refresh_tokens (family_id);

CREATE TABLE bank_accounts (
  id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id           uuid NOT NULL REFERENCES users(id),
  bank_bin           text NOT NULL CHECK (bank_bin ~ '^[0-9]{6}$'),
  bank_name          text NOT NULL,
  account_number     text NOT NULL CHECK (account_number ~ '^[A-Za-z0-9]{1,19}$'),
  account_holder     text NOT NULL,
  webhook_secret_enc bytea NOT NULL,
  active             boolean NOT NULL DEFAULT true,
  last_webhook_at    timestamptz,
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL DEFAULT now(),
  UNIQUE (owner_id, bank_bin, account_number)
);

CREATE TABLE properties (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  name            text NOT NULL,
  address         text NOT NULL,
  billing_day     smallint NOT NULL DEFAULT 1 CHECK (billing_day BETWEEN 1 AND 28),
  due_days        smallint NOT NULL DEFAULT 5 CHECK (due_days BETWEEN 1 AND 30),
  hold_hours      smallint NOT NULL DEFAULT 48 CHECK (hold_hours BETWEEN 1 AND 720),
  bank_account_id uuid REFERENCES bank_accounts(id),
  archived_at     timestamptz,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_properties_owner ON properties (owner_id);

CREATE TABLE rooms (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  property_id   uuid NOT NULL REFERENCES properties(id),
  code          text NOT NULL,
  floor         smallint,
  base_rent     bigint NOT NULL CHECK (base_rent >= 0),
  max_occupants smallint NOT NULL DEFAULT 4 CHECK (max_occupants BETWEEN 1 AND 20),
  maintenance   boolean NOT NULL DEFAULT false,
  note          text,
  archived_at   timestamptz,
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now(),
  UNIQUE (property_id, code)
);

CREATE TABLE services (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  property_id uuid NOT NULL REFERENCES properties(id),
  name        text NOT NULL,
  kind        text NOT NULL CHECK (kind IN ('METERED','FIXED','PER_PERSON')),
  utility     text CHECK (utility IN ('ELECTRICITY','WATER')),
  unit        text NOT NULL,
  active      boolean NOT NULL DEFAULT true,
  created_at  timestamptz NOT NULL DEFAULT now(),
  UNIQUE (property_id, name),
  CHECK (utility IS DISTINCT FROM 'ELECTRICITY' OR kind = 'METERED')
);

CREATE TABLE service_prices (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  service_id     uuid NOT NULL REFERENCES services(id),
  effective_from date NOT NULL,
  model          text NOT NULL CHECK (model IN ('FLAT','TIERED')),
  unit_price     numeric(12,2),
  tiers          jsonb,
  created_by     uuid REFERENCES users(id),
  created_at     timestamptz NOT NULL DEFAULT now(),
  UNIQUE (service_id, effective_from),
  CHECK (CASE model
           WHEN 'FLAT' THEN unit_price IS NOT NULL AND unit_price >= 0 AND tiers IS NULL
           ELSE unit_price IS NULL AND tiers IS NOT NULL AND jsonb_typeof(tiers) = 'array'
         END)
);

CREATE TABLE tenants (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  user_id         uuid REFERENCES users(id),
  full_name       text NOT NULL,
  phone           text,
  email           text,
  id_number_enc   bytea,
  id_number_last4 text CHECK (id_number_last4 ~ '^[0-9]{4}$'),
  consent_at      timestamptz,
  anonymized_at   timestamptz,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  UNIQUE (owner_id, user_id)
);
CREATE INDEX ix_tenants_owner ON tenants (owner_id);

CREATE TABLE one_time_tokens (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  purpose    text NOT NULL CHECK (purpose IN ('TENANT_INVITE','PASSWORD_RESET')),
  user_id    uuid REFERENCES users(id),
  tenant_id  uuid REFERENCES tenants(id),
  token_hash text NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL,
  used_at    timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  CHECK (CASE purpose WHEN 'TENANT_INVITE' THEN tenant_id IS NOT NULL ELSE user_id IS NOT NULL END)
);

CREATE TABLE contracts (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id       uuid NOT NULL REFERENCES users(id),
  room_id        uuid NOT NULL REFERENCES rooms(id),
  tenant_id      uuid NOT NULL REFERENCES tenants(id),
  status         text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACTIVE','ENDED','CANCELLED')),
  start_date     date NOT NULL,
  billing_from   date NOT NULL,
  end_date       date,
  move_out_date  date,
  monthly_rent   bigint NOT NULL CHECK (monthly_rent >= 0),
  deposit_amount bigint NOT NULL DEFAULT 0 CHECK (deposit_amount >= 0),
  holding_amount bigint NOT NULL DEFAULT 0,
  hold_until     timestamptz,
  forfeit_on_early_exit boolean NOT NULL DEFAULT false,
  occupant_count smallint NOT NULL CHECK (occupant_count BETWEEN 1 AND 20),
  note           text,
  activated_at   timestamptz,
  ended_at       timestamptz,
  cancelled_at   timestamptz,
  cancel_reason  text CHECK (cancel_reason IN ('HOLD_EXPIRED','TENANT_WITHDREW','OWNER_WITHDREW','MUTUAL')),
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now(),
  CHECK (billing_from >= start_date),
  CHECK (end_date IS NULL OR end_date >= start_date),
  CHECK (move_out_date IS NULL OR move_out_date >= billing_from),
  CHECK (holding_amount BETWEEN 0 AND deposit_amount AND (holding_amount > 0) = (deposit_amount > 0)),
  CHECK (hold_until IS NULL OR deposit_amount > 0),
  CHECK (NOT forfeit_on_early_exit OR end_date IS NOT NULL),
  CHECK ((status = 'CANCELLED') = (cancel_reason IS NOT NULL))
);
CREATE UNIQUE INDEX uq_contract_active_room  ON contracts (room_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uq_contract_pending_room ON contracts (room_id) WHERE status = 'PENDING';
CREATE INDEX ix_contracts_owner_status ON contracts (owner_id, status);
CREATE INDEX ix_contracts_tenant ON contracts (tenant_id);

CREATE TABLE contract_services (
  contract_id uuid NOT NULL REFERENCES contracts(id),
  service_id  uuid NOT NULL REFERENCES services(id),
  quantity    numeric(12,2) NOT NULL DEFAULT 1 CHECK (quantity > 0),
  PRIMARY KEY (contract_id, service_id)
);

CREATE TABLE meter_readings (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  contract_id     uuid NOT NULL REFERENCES contracts(id),
  service_id      uuid NOT NULL REFERENCES services(id),
  kind            text NOT NULL CHECK (kind IN ('INITIAL','MONTHLY','FINAL')),
  period          text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  reading_date    date NOT NULL,
  previous_value  numeric(12,2) NOT NULL CHECK (previous_value >= 0),
  current_value   numeric(12,2) NOT NULL CHECK (current_value >= 0),
  replaced        boolean NOT NULL DEFAULT false,
  old_final_value numeric(12,2),
  new_start_value numeric(12,2),
  consumption     numeric(12,2) GENERATED ALWAYS AS (
    CASE WHEN replaced
         THEN (old_final_value - previous_value) + (current_value - new_start_value)
         ELSE current_value - previous_value END) STORED,
  recorded_by     uuid REFERENCES users(id),
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  UNIQUE (contract_id, service_id, kind, period),
  CHECK (CASE WHEN replaced
              THEN old_final_value IS NOT NULL AND new_start_value IS NOT NULL
                   AND old_final_value >= previous_value AND current_value >= new_start_value
              ELSE old_final_value IS NULL AND new_start_value IS NULL
                   AND current_value >= previous_value END)
);
CREATE UNIQUE INDEX uq_reading_initial ON meter_readings (contract_id, service_id) WHERE kind = 'INITIAL';
CREATE UNIQUE INDEX uq_reading_final   ON meter_readings (contract_id, service_id) WHERE kind = 'FINAL';

CREATE TABLE invoices (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id     uuid NOT NULL REFERENCES users(id),
  contract_id  uuid NOT NULL REFERENCES contracts(id),
  type         text NOT NULL CHECK (type IN ('DEPOSIT','MONTHLY','SETTLEMENT')),
  period       text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  status       text NOT NULL DEFAULT 'DRAFT'
               CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','VOID')),
  issue_date   date,
  due_date     date,
  total_amount bigint NOT NULL DEFAULT 0,
  paid_amount  bigint NOT NULL DEFAULT 0 CHECK (paid_amount >= 0),
  payment_code text UNIQUE CHECK (payment_code ~ '^PT[0-9]{8}$'),
  void_reason  text,
  voided_at    timestamptz,
  created_at   timestamptz NOT NULL DEFAULT now(),
  updated_at   timestamptz NOT NULL DEFAULT now(),
  CHECK (status = 'DRAFT' OR (issue_date IS NOT NULL AND due_date IS NOT NULL
                              AND payment_code IS NOT NULL AND total_amount >= 0)),
  CHECK (CASE status
           WHEN 'PAID'           THEN paid_amount = total_amount
           WHEN 'PARTIALLY_PAID' THEN paid_amount > 0 AND paid_amount < total_amount
           ELSE paid_amount = 0 END),
  CHECK ((status = 'VOID') = (void_reason IS NOT NULL))
);
CREATE UNIQUE INDEX uq_invoice_live ON invoices (contract_id, type, period) WHERE status <> 'VOID';
CREATE INDEX ix_invoices_owner_period ON invoices (owner_id, period, status);
CREATE INDEX ix_invoices_open_due ON invoices (due_date) WHERE status IN ('ISSUED','PARTIALLY_PAID');

CREATE TABLE invoice_lines (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id  uuid NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
  kind        text NOT NULL CHECK (kind IN ('RENT','METERED','FIXED','PER_PERSON','ADJUSTMENT','CHARGE','DEPOSIT')),
  service_id  uuid REFERENCES services(id),
  reading_id  uuid REFERENCES meter_readings(id),
  price_id    uuid REFERENCES service_prices(id),
  description text NOT NULL,
  quantity    numeric(12,2) NOT NULL DEFAULT 1,
  unit_price  numeric(12,2),
  amount      bigint NOT NULL,
  detail      jsonb,
  sort_order  smallint NOT NULL DEFAULT 0,
  CHECK (kind = 'ADJUSTMENT' OR amount >= 0)
);
CREATE INDEX ix_lines_invoice ON invoice_lines (invoice_id);

CREATE TABLE bank_transactions (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id        uuid NOT NULL REFERENCES users(id),
  bank_account_id uuid NOT NULL REFERENCES bank_accounts(id),
  provider_tx_id  bigint NOT NULL CHECK (provider_tx_id > 0),
  reference_code  text,
  transacted_at   timestamptz NOT NULL,
  amount          bigint NOT NULL CHECK (amount > 0),
  content         text NOT NULL,
  detected_code   text,
  status          text NOT NULL DEFAULT 'UNMATCHED' CHECK (status IN ('UNMATCHED','MATCHED','IGNORED')),
  contract_id     uuid REFERENCES contracts(id),
  matched_by      uuid REFERENCES users(id),
  matched_at      timestamptz,
  ignore_reason   text,
  raw_payload     jsonb NOT NULL,
  received_at     timestamptz NOT NULL DEFAULT now(),
  UNIQUE (bank_account_id, provider_tx_id),
  CHECK ((status = 'MATCHED') = (contract_id IS NOT NULL)),
  CHECK ((status = 'IGNORED') = (ignore_reason IS NOT NULL))
);
CREATE INDEX ix_banktx_owner_status ON bank_transactions (owner_id, status, transacted_at DESC);

CREATE TABLE payments (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  invoice_id          uuid NOT NULL REFERENCES invoices(id),
  method              text NOT NULL CHECK (method IN ('BANK_TRANSFER','CASH','MANUAL_TRANSFER','CREDIT','DEPOSIT')),
  amount              bigint NOT NULL CHECK (amount > 0),
  bank_transaction_id uuid REFERENCES bank_transactions(id),
  paid_on             date NOT NULL,
  note                text,
  recorded_by         uuid REFERENCES users(id),
  idempotency_key     uuid UNIQUE,
  created_at          timestamptz NOT NULL DEFAULT now(),
  reversed_at         timestamptz,
  reversed_by         uuid REFERENCES users(id),
  reversal_reason     text,
  CHECK ((method = 'BANK_TRANSFER') = (bank_transaction_id IS NOT NULL)),
  CHECK (method NOT IN ('CASH','MANUAL_TRANSFER') OR (recorded_by IS NOT NULL AND idempotency_key IS NOT NULL)),
  CHECK ((reversed_at IS NULL) = (reversal_reason IS NULL))
);
CREATE INDEX ix_payments_invoice ON payments (invoice_id);
CREATE INDEX ix_payments_banktx ON payments (bank_transaction_id);

CREATE TABLE ledger_entries (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  contract_id         uuid NOT NULL REFERENCES contracts(id),
  bucket              text NOT NULL CHECK (bucket IN ('CREDIT','DEPOSIT')),
  reason              text NOT NULL,
  amount              bigint NOT NULL,
  invoice_id          uuid REFERENCES invoices(id),
  payment_id          uuid REFERENCES payments(id),
  bank_transaction_id uuid REFERENCES bank_transactions(id),
  occurred_on         date NOT NULL,
  note                text,
  created_by          uuid REFERENCES users(id),
  created_at          timestamptz NOT NULL DEFAULT now(),
  CHECK (
    (bucket = 'CREDIT'  AND amount > 0 AND reason IN ('OVERPAID','RENT_REFUND','CREDIT_RESTORED')) OR
    (bucket = 'CREDIT'  AND amount < 0 AND reason IN ('OVERPAID_REVERSED','CREDIT_APPLIED','CREDIT_REFUNDED')) OR
    (bucket = 'DEPOSIT' AND amount > 0 AND reason IN ('DEPOSIT_RECEIVED','DEPOSIT_COMPENSATION')) OR
    (bucket = 'DEPOSIT' AND amount < 0 AND reason IN ('DEPOSIT_REVERSED','DEPOSIT_APPLIED','DEPOSIT_FORFEITED','DEPOSIT_REFUNDED'))
  )
);
CREATE INDEX ix_ledger_contract ON ledger_entries (contract_id, bucket);

CREATE TABLE notifications (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  dedupe_key      text NOT NULL UNIQUE,
  kind            text NOT NULL CHECK (kind IN ('TENANT_INVITE','PASSWORD_RESET','INVOICE_ISSUED','PAYMENT_RECEIVED',
                                                'DUE_SOON','OVERDUE_1','OVERDUE_4','OVERDUE_7','CONTRACT_CANCELLED')),
  invoice_id      uuid REFERENCES invoices(id),
  recipient_email text NOT NULL,
  payload         jsonb NOT NULL,
  status          text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SENT','FAILED')),
  attempts        smallint NOT NULL DEFAULT 0,
  next_attempt_at timestamptz NOT NULL DEFAULT now(),
  sent_at         timestamptz,
  last_error      text,
  created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_due ON notifications (next_attempt_at) WHERE status = 'PENDING';

CREATE TABLE utility_bills (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  service_id uuid NOT NULL REFERENCES services(id),
  period     text NOT NULL CHECK (period ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
  amount     bigint NOT NULL CHECK (amount >= 0),
  note       text,
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (service_id, period)
);

CREATE TABLE audit_logs (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  owner_id    uuid REFERENCES users(id),
  actor_type  text NOT NULL CHECK (actor_type IN ('USER','SYSTEM','SEPAY')),
  actor_id    uuid,
  entity_type text NOT NULL,
  entity_id   uuid NOT NULL,
  action      text NOT NULL,
  before_data jsonb,
  after_data  jsonb,
  trace_id    text,
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_entity ON audit_logs (entity_type, entity_id, created_at DESC);

-- Sổ cái và nhật ký chỉ cho thêm dòng
CREATE FUNCTION forbid_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'APPEND_ONLY: %', TG_TABLE_NAME;
END $$;
CREATE TRIGGER trg_ledger_append_only BEFORE UPDATE OR DELETE ON ledger_entries
  FOR EACH ROW EXECUTE FUNCTION forbid_change();
CREATE TRIGGER trg_audit_append_only BEFORE UPDATE OR DELETE ON audit_logs
  FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- Dòng hóa đơn chỉ sửa được khi hóa đơn còn là bản nháp
CREATE FUNCTION forbid_issued_line_change() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE s text;
BEGIN
  SELECT status INTO s FROM invoices
   WHERE id = CASE WHEN TG_OP = 'DELETE' THEN OLD.invoice_id ELSE NEW.invoice_id END;
  IF s IS NOT NULL AND s <> 'DRAFT' THEN
    RAISE EXCEPTION 'INVOICE_NOT_DRAFT';
  END IF;
  RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END $$;
CREATE TRIGGER trg_lines_only_draft BEFORE INSERT OR UPDATE OR DELETE ON invoice_lines
  FOR EACH ROW EXECUTE FUNCTION forbid_issued_line_change();
```

## Phụ lục B. Mã lỗi

| Mã | HTTP | Khi nào |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Thiếu trường, sai định dạng, thiếu `Idempotency-Key` |
| `TOKEN_INVALID` | 400 | Liên kết mời hoặc đặt lại mật khẩu sai, đã dùng hoặc hết hạn |
| `BANK_ACCOUNT_MISMATCH` | 400 | Webhook của một tài khoản khác |
| `UNAUTHENTICATED` | 401 | Thiếu hoặc sai token, sai chữ ký webhook |
| `INVALID_CREDENTIALS` | 401 | Sai email hoặc mật khẩu |
| `NOT_FOUND` | 404 | Không có, hoặc thuộc người khác |
| `EMAIL_TAKEN` | 409 | Email đã thuộc một tài khoản |
| `HAS_OPEN_CONTRACT` | 409 | Lưu trữ nhà trọ hoặc ẩn danh khi còn hợp đồng `PENDING`, `ACTIVE` |
| `BALANCE_NOT_SETTLED` | 409 | Ẩn danh khi còn nợ hoặc còn tiền cần hoàn |
| `ROOM_IN_MAINTENANCE` | 409 | Lập hợp đồng cho phòng đang bảo trì |
| `ROOM_OCCUPIED` | 409 | Phòng còn hợp đồng `ACTIVE` |
| `ROOM_RESERVED` | 409 | Phòng đã có hợp đồng `PENDING` |
| `PRICE_IN_USE` | 409 | Sửa, xóa giá đã dùng trong hóa đơn phát hành |
| `DEPOSIT_NOT_PAID` | 409 | Nhận phòng khi chưa trả đủ cọc |
| `READING_LOCKED` | 409 | Sửa chỉ số đã vào hóa đơn hoặc đã có chỉ số mới hơn |
| `INVOICE_NOT_DRAFT` | 409 | Sửa, phát hành, xóa hóa đơn không còn là bản nháp |
| `DRAFT_CHANGED` | 409 | Tổng bản nháp khác số chủ trọ đang xem |
| `INVOICE_NOT_PAYABLE` | 409 | Thu tay hoặc gán tiền vào hóa đơn của hợp đồng đã hủy, hoặc hóa đơn không ở `ISSUED`, `PARTIALLY_PAID` |
| `INVOICE_NOT_VOIDABLE` | 409 | Hủy bản nháp, hóa đơn đã hủy, hoặc hủy riêng hóa đơn cọc |
| `INVOICE_HAS_PAYMENTS` | 409 | Hủy hóa đơn đã có tiền trả vào |
| `PAYMENT_ALREADY_REVERSED` | 409 | Đảo một khoản hai lần |
| `PAYMENT_NOT_REVERSIBLE` | 409 | Đảo khoản không phải thu tay |
| `CREDIT_ALREADY_USED` | 409 | Hủy khớp khi tiền thừa đã dùng |
| `DEPOSIT_ALREADY_USED` | 409 | Đảo khi tiền cọc đã mất, đã đền, đã hoàn hoặc đã trừ nợ |
| `DEPOSIT_CHANGED` | 409 | Hủy hợp đồng khi số cọc đang giữ đã khác số chủ trọ đang xem |
| `TRANSACTION_ALREADY_HANDLED` | 409 | Gán hoặc bỏ qua giao dịch không còn `UNMATCHED` |
| `TRANSACTION_NOT_MATCHED` | 409 | Hủy khớp giao dịch chưa khớp |
| `CONTRACT_NOT_PENDING` | 409 | Nhận phòng, đổi hạn giữ phòng hoặc hủy hợp đồng không ở `PENDING` |
| `CONTRACT_NOT_ACTIVE` | 409 | Thanh lý hợp đồng không ở `ACTIVE` |
| `CONTRACT_ENDED` | 409 | Đảo hoặc hủy khớp sau khi thanh lý |
| `CONTRACT_NOT_CLOSED` | 409 | Ghi hoàn tiền khi hợp đồng chưa `ENDED`, `CANCELLED` |
| `DRAFT_INVOICE_EXISTS` | 409 | Thanh lý khi còn bản nháp |
| `MONTHLY_INVOICE_MISSING` | 409 | Thanh lý khi thiếu hóa đơn của kỳ trước |
| `FUTURE_INVOICE_EXISTS` | 409 | Thanh lý khi có hóa đơn của kỳ sau |
| `SETTLEMENT_CHANGED` | 409 | Số liệu thanh lý khác bản xem trước |
| `TOO_MANY_OCCUPANTS` | 422 | Số người vượt sức chứa của phòng |
| `CONSENT_REQUIRED` | 422 | Nhập số giấy tờ khi chưa có đồng ý |
| `INITIAL_READING_MISSING` | 422 | Nhận phòng hoặc thêm dịch vụ mà thiếu chỉ số đầu |
| `READING_LOWER_THAN_PREVIOUS` | 422 | Chỉ số mới nhỏ hơn lần trước |
| `READING_MISSING` | 422 | Phát hành khi thiếu chỉ số |
| `PRICE_MISSING` | 422 | Không có đơn giá hiệu lực |
| `NEGATIVE_TOTAL` | 422 | Tổng hóa đơn âm |
| `AMOUNT_EXCEEDS_REMAINING` | 422 | Thu tay nhiều hơn số còn lại |
| `DEPOSIT_HANDLING_REQUIRED` | 422 | Hủy hợp đồng đã nhận cọc mà chưa chọn cách xử lý tiền cọc |
| `DEPOSIT_HANDLING_NOT_ALLOWED` | 422 | Cách xử lý hoặc số tiền cọc không đúng điều kiện của BR-27 |
| `MOVE_OUT_DATE_REQUIRED` | 422 | Thanh lý khi chưa tới hoặc chưa có ngày trả phòng |
| `FINAL_READING_MISSING` | 422 | Thanh lý khi thiếu chỉ số cuối |
| `REFUND_EXCEEDS_BALANCE` | 422 | Hoàn nhiều hơn số dư |
| `TOO_MANY_ATTEMPTS` | 429 | Đăng nhập sai quá nhiều lần |

## Phụ lục C. Dữ liệu mẫu

Dữ liệu mẫu hoàn toàn giả, tạo bằng một lệnh và chạy lại được nhiều lần.

- Chủ trọ `chutro@example.com`, mật khẩu lấy từ `SEED_PASSWORD`. Nhà trọ “Hoa Mai”: ngày chốt 1, hạn 5 ngày, 12 phòng P101 đến P106 và P201 đến P206, giá 2.000.000 đến 3.000.000.
- Dịch vụ và đơn giá như ví dụ mục 4.8.
- 8 phòng đang ở, 1 phòng đã cọc, 1 phòng chờ cọc còn hạn giữ, 1 phòng bảo trì, 1 phòng trống vừa thanh lý và còn tiền phải hoàn.
- Có ít nhất 1 hóa đơn quá hạn, 1 hóa đơn trả một phần, 2 giao dịch chưa khớp và 1 hợp đồng có tiền thừa.
- Người thuê tên “Người thuê 01” trở đi, email `nguoithue01@example.com` trở đi, không có số giấy tờ.
- Chủ trọ thứ hai `chutro2@example.com` với nhà trọ “Bình An” 2 phòng, dùng cho AT-01.

## Phụ lục D. Biến môi trường

| Tên | Ví dụ | Ý nghĩa |
| --- | --- | --- |
| `DATABASE_URL` | `jdbc:postgresql://postgres:5432/qlpt` | Kết nối cơ sở dữ liệu |
| `DATABASE_USER`, `DATABASE_PASSWORD` |  | Tài khoản cơ sở dữ liệu |
| `JWT_SECRET` | 64 byte ngẫu nhiên | Ký access token |
| `APP_ENCRYPTION_KEY` | 32 byte, base64 | Mã hóa khóa webhook và số giấy tờ |
| `APP_PUBLIC_URL` | `https://qlpt.example.com` | Dựng địa chỉ webhook và liên kết trong email |
| `FRONTEND_ORIGIN` | `http://localhost:5173` | Miền được phép qua CORS |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` | `mailpit`, `1025` | Máy chủ email |
| `MAIL_FROM` | `QLPT <no-reply@example.com>` | Địa chỉ gửi |
| `ELECTRICITY_WARN_PRICE` | `2518` | Ngưỡng cảnh báo giá điện: giá bậc 2 là 2.289 cộng thuế 10%. Cập nhật khi biểu giá hoặc thuế đổi |
| `SCHEDULER_ENABLED` | `true` | Tắt việc nền khi chạy test hoặc khi chờ phát lại webhook (mục 8.4) |
| `SEED_PASSWORD` |  | Mật khẩu của dữ liệu mẫu |

## Phụ lục E. Biểu giá điện sinh hoạt

Giá áp dụng từ 01/11/2026 theo [Quyết định 2892/QĐ-BCT](https://baovanhoa.vn/gia-dien-giam-nguoi-thue-tro-co-duoc-giam-tien-dien.html), chưa gồm thuế. Đối chiếu văn bản gốc trước khi dùng thật.

| Bậc | Sản lượng một định mức (kWh/tháng) | Đơn giá (đồng/kWh) |
| --- | --- | --- |
| 1 | 0 đến 100 | 1.901 |
| 2 | 101 đến 200 | 2.289 |
| 3 | 201 đến 400 | 2.894 |
| 4 | 401 đến 700 | 3.456 |
| 5 | Từ 701 | 3.844 |

Cột `service_prices.tiers` lưu như sau:

```json
[
  { "upTo": 100, "price": 1901 },
  { "upTo": 200, "price": 2289 },
  { "upTo": 400, "price": 2894 },
  { "upTo": 700, "price": 3456 },
  { "upTo": null, "price": 3844 }
]
```

## Phụ lục F. Email

| Loại | Tiêu đề | Nội dung bắt buộc | `dedupe_key` |
| --- | --- | --- | --- |
| `TENANT_INVITE` | Lời mời xem hóa đơn phòng {phòng} | Tên nhà trọ, liên kết có hạn 72 giờ | `token:{tokenId}` |
| `PASSWORD_RESET` | Đặt lại mật khẩu | Liên kết có hạn 30 phút | `token:{tokenId}` |
| `INVOICE_ISSUED` | Tiền trọ {kỳ} phòng {phòng}: {số tiền}, hạn {ngày} | Các dòng tiền, QR, thông tin chuyển khoản, liên kết xem | `invoice:{invoiceId}:INVOICE_ISSUED` |
| `INVOICE_ISSUED` cho hóa đơn cọc | Tiền cọc phòng {phòng}: {tiền giữ chỗ}, giữ phòng đến {giờ} ngày {ngày} | Tiền giữ chỗ, hạn giữ phòng (nếu có), hạn trả đủ tiền cọc, tiền cọc sẽ ra sao nếu mỗi bên đổi ý (BR-27), QR | `invoice:{invoiceId}:INVOICE_ISSUED` |
| `PAYMENT_RECEIVED` | Đã nhận {số tiền} cho phòng {phòng} | Số vừa nhận, số còn lại, tiền thừa | `tx:{bankTransactionId}:{contractId}` hoặc `payment:{paymentId}` |
| `DUE_SOON` | Tiền trọ phòng {phòng} đến hạn ngày {ngày} | Số còn lại, hạn trả, QR | `invoice:{invoiceId}:DUE_SOON` |
| `OVERDUE_1`, `OVERDUE_4`, `OVERDUE_7` | Tiền trọ phòng {phòng} quá hạn {số ngày} ngày | Số còn lại, QR, số điện thoại chủ trọ | `invoice:{invoiceId}:{kind}` |
| `CONTRACT_CANCELLED` | Đã hủy hợp đồng phòng {phòng} | Lý do, số tiền sẽ hoàn hoặc đền, lời nhắc không chuyển tiền bằng mã cũ | `contract:{contractId}:CONTRACT_CANCELLED` |

Email về hóa đơn luôn có dòng “Phiếu báo tiền trọ, không thay thế hóa đơn điện tử”.
