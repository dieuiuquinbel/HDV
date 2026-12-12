# KỊCH BẢN THUYẾT TRÌNH & PHÂN CÔNG CHI TIẾT 5 THÀNH VIÊN — HỆ THỐNG ESPORTKING (MICROSERVICES)

> **Đồ án môn học:** Phát triển Phần mềm Hướng Dịch vụ (SOA & Microservices)  
> **Đề tài:** Xây dựng Hệ thống Đặt sân Thể thao Trực tuyến ESportKing  
> **Trường / Khoa:** Trường Đại học Kiến trúc Hà Nội — Khoa Công nghệ Thông tin  
> **Lớp / Nhóm:** 23CN1 — Nhóm 7 | **GVHD:** ThS. TS. Nguyễn Hồng Thanh  
> **Kiến trúc:** 1 API Gateway + 5 Business Microservices | Database-per-Service (5 Schema MySQL 8.0) | Redis 7 | RabbitMQ 3.13 | Docker Compose (10 containers)  
> **Liên kết tài liệu:** Xem hướng dẫn cài đặt, chạy chương trình & đặc tả nghiệp vụ/bảo mật tại **[README.md](README.md)** | Xem cấu trúc thư mục & phân công nhóm tại **[CAU_TRUC_CHUONG_TRINH_VA_PHAN_CONG_NHOM.md](CAU_TRUC_CHUONG_TRINH_VA_PHAN_CONG_NHOM.md)**

---

## MỤC LỤC NHANH

1. [Phân công 5 thành viên & Bản đồ giao tiếp tổng thể](#1-phân-công-5-thành-viên--bản-đồ-giao-tiếp-tổng-thể)
2. [Quy ước chung về Bảo mật & Database-per-Service (Cả nhóm phải thuộc)](#2-quy-ước-chung-về-bảo-mật--database-per-service-cả-nhóm-phải-thuộc)
3. [NGƯỜI 1 (Chủ nhóm): `api-gateway` (:8080) & `user-service` (:8081)](#3-người-1-chủ-nhóm--api-gateway-8080--user-service-8081)
4. [NGƯỜI 2: `court-service` (:8082) — Quản lý Cơ sở, Sân & Bảng giá](#4-người-2--court-service-8082--quản-lý-cơ-sở-sân--bảng-giá)
5. [NGƯỜI 3: `booking-service` (:8083) — Lõi Đặt sân, Chống trùng, QR, AI & Phục vụ](#5-người-3--booking-service-8083--lõi-đặt-sân-chống-trùng-qr-ai--phục-vụ)
6. [NGƯỜI 4: `payment-service` (:8084) — Thanh toán 3 kênh, Ví SportPay, Hoàn tiền & Hóa đơn PDF](#6-người-4--payment-service-8084--thanh-toán-3-kênh-ví-sportpay-hoàn-tiền--hóa-đơn-pdf)
7. [NGƯỜI 5: `notification-service` (:8085) — Thông báo Bất đồng bộ RabbitMQ & Email HTML](#7-người-5--notification-service-8085--thông-báo-bất-đồng-bộ-rabbitmq--email-html)
8. [Kịch Bản 7 Bước Demo Trực Tiếp Trước Hội Đồng](#8-kịch-bản-7-bước-demo-trực-tiếp-trước-hội-đồng)
9. [Bộ Câu Hỏi Phản Biện Chung Của Hội Đồng](#9-bộ-câu-hỏi-phản-biện-chung-của-hội-đồng)

---

## 1. Phân công 5 thành viên & Bản đồ giao tiếp tổng thể

| Thứ tự | Thành viên *(có thể đổi tên nếu nhóm sắp lại)* | Service phụ trách | Port | Database Schema | Vai trò khi thuyết trình |
| :---: | :--- | :--- | :---: | :--- | :--- |
| **1** | **Nguyễn Xuân Diệu** *(Chủ nhóm — 2355010036)* | `api-gateway` + `user-service` | `8080` & `8081` | Redis + `user_db` (2 bảng) | Mở đầu, kiến trúc tổng thể, cổng bảo mật & định danh tài khoản |
| **2** | **Lê Huy Hoàng** *(2355010084)* | `court-service` | `8082` | `court_db` (8 bảng) | Danh mục 3 cơ sở HN, 30 sân, 4 môn, tiện ích, giờ mở cửa & bảng giá |
| **3** | **Lê Quang Trung** *(2355010200)* | `booking-service` | `8083` | `booking_db` (9 bảng) | Lưới 30p, khóa chống trùng, báo giá/voucher, QR Check-in, AI, phục vụ |
| **4** | **Trần Văn Bảo** | `payment-service` | `8084` | `payment_db` (6 bảng) | VietQR EMVCo, Visa demo, Ví SportPay (khóa bi quan), hoàn tiền, PDF |
| **5** | **Nguyễn Trần Tuấn Anh** *(2355010012)* | `notification-service` | `8085` | `notification_db` (1 bảng) | RabbitMQ Consumer + DLQ, chống trùng `event_id`, Fallback REST, Email |

### Sơ đồ giao tiếp giữa 6 Service

```mermaid
flowchart LR
    FE["Frontend React 18\n(:5173)"] --> GW["1. api-gateway (:8080)\nJWT + CSRF + Rate Limit + Route"]
    GW -->|"X-Gateway-Token\nX-User-Id / Role"| US["1. user-service (:8081)\nuser_db"]
    GW --> CS["2. court-service (:8082)\ncourt_db"]
    GW --> BS["3. booking-service (:8083)\nbooking_db"]
    GW --> PS["4. payment-service (:8084)\npayment_db"]
    GW --> NS["5. notification-service (:8085)\nnotification_db"]

    GW <-->|"tokenVersion"| RD[("Redis 7")]
    US -->|"Cập nhật tokenVersion"| RD
    GW -.->|"Fallback REST"| US

    BS -->|"REST: /internal/v1/courts/*"| CS
    BS <-->|"REST 2 chiều:\npayable-summary / confirm / refund / reject"| PS
    BS -->|"AMQP (RabbitMQ)\nhoặc Fallback REST"| MQ(("RabbitMQ 3.13\n+ DLQ"))
    PS -->|"AMQP (RabbitMQ)\nhoặc Fallback REST"| MQ
    MQ -->|"@RabbitListener"| NS
    NS -->|"REST: /internal/v1/users/{id}/contact"| US
```

---

## 2. Quy ước chung về Bảo mật & Database-per-Service (Cả nhóm phải thuộc)

Nếu giảng viên hỏi bất kỳ thành viên nào 2 câu kinh điển dưới đây, cả nhóm trả lời thống nhất:

1. **Tại sao không tạo Khóa ngoại (Foreign Key) giữa các Database?**
   - Hệ thống áp dụng mẫu thiết kế **Database-per-Service**: mỗi service sở hữu 1 schema MySQL riêng (`user_db`, `court_db`, `booking_db`, `payment_db`, `notification_db`), không cho phép `JOIN` chéo DB hay tạo `FOREIGN KEY` chéo schema.
   - Lý do: giữ **tính độc lập triển khai và tách biệt lỗi (loose coupling)**. Nếu đặt FK vật lý xuyên DB thì khi muốn tách 1 service sang máy chủ DB khác hoặc thay đổi cấu trúc bảng sẽ phá vỡ toàn bộ hệ thống.
   - Thay vào đó, các service liên kết **logic** qua mã định danh (`user_id`, `customer_id`, `owner_id`, `court_id`, `booking_id`, `event_id`) và xác thực/đồng bộ dữ liệu qua **Internal REST API (`/internal/v1/**`)** hoặc **RabbitMQ**.

2. **Cơ chế tin cậy giữa các Service như thế nào?**
   - **Luồng từ trình duyệt vào:** Frontend → `api-gateway` (`:8080`). Gateway xóa sạch header giả mạo từ client, kiểm tra JWT (Cookie HttpOnly) + `tokenVersion` trên Redis + CSRF, rồi tự gắn `X-Gateway-Token`, `X-User-Id`, `X-User-Role` chuyển xuống service. Mỗi service đều có lớp `BoLocXacThucGateway.java` kiểm tra đúng `X-Gateway-Token` mới cho đi qua.
   - **Luồng gọi nội bộ giữa các service (`/internal/v1/**`):** Gateway chặn tuyệt đối từ bên ngoài (`403 Forbidden`). Chỉ các service trong mạng Docker `sport-network` mới gọi được nhau và bắt buộc gửi kèm header `X-Internal-Api-Key` trùng khóa bí mật dùng chung + `X-Correlation-Id` để truy vết log.

---

## 3. NGƯỜI 1 (Chủ nhóm) — `api-gateway` (:8080) & `user-service` (:8081)

> **Người trình bày:** Nguyễn Xuân Diệu *(Chủ nhóm)* | **Thời lượng gợi ý:** 2–2.5 phút (nếu nói ghép phần nhóm)

### 3.1. Vai trò & Nhiệm vụ
- **`api-gateway` (:8080):** Cổng vào duy nhất (Single Entry Point) dùng **Spring Cloud Gateway Reactive**. Định tuyến 14 nhóm route `/api/v1/**` tới 5 service; chặn `/internal/**`; giới hạn tần suất (Rate Limit: 40 req/phút cho Auth, 25 req/phút cho AI); tước header giả mạo; kiểm tra Double-Submit CSRF và giải mã JWT Cookie HttpOnly đối chiếu Redis `tokenVersion`.
- **`user-service` (:8081):** Quản lý vòng đời tài khoản (đăng ký, gửi OTP Email bất đồng bộ `@Async`, xác thực OTP, đăng nhập/đăng xuất, cấp Cookie HttpOnly + CSRF, quản trị tài khoản Admin, khóa tài khoản thu hồi phiên tức thì qua Redis).

### 3.2. Chi tiết từng file mã nguồn (Ở đâu & Tác dụng gì)

#### A. Module `api-gateway/`
| Đường dẫn file | Tác dụng chính |
| :--- | :--- |
| `api-gateway/src/main/java/com/sportbooking/apigateway/UngDungCongApi.java` | Class khởi chạy Spring Boot (`@SpringBootApplication`) cho cổng API Gateway. |
| `.../cauhinh/CauHinhDinhTuyen.java` | Khai báo `RouteLocator` ánh xạ 14 đường dẫn `/api/v1/**` (dùng `stripPrefix(2)`) tới 5 service `8081–8085` và cấu hình `CorsWebFilter` cho phép gửi Cookie (`allowCredentials=true`). |
| `.../cauhinh/BoLocBaoMatVaCsrf.java` | `GlobalFilter` bảo mật trung tâm: (1) chặn mọi request `/internal/**` từ ngoài (403); (2) áp Rate Limit cho `/auth/**` và `/bookings/assistant/**`; (3) xóa sạch header giả mạo `X-User-*`, `X-Gateway-Token`; (4) kiểm tra Double-Submit CSRF (`XSRF-TOKEN` ↔ `X-CSRF-Token`); (5) xác thực JWT + gắn header tin cậy xuống downstream. |
| `.../dichvu/DichVuKiemTraToken.java` | Giải mã JWT từ Cookie `access_token`, kiểm tra `user:token_version:{id}` trên **Redis** (nếu Redis lỗi thì fallback gọi `GET /internal/v1/users/{id}/token-version` trên `user-service`). Nếu `tokenVersion == -1` hoặc không khớp → từ chối `401`. |
| `api-gateway/src/main/resources/application.yml` | Cấu hình port `8080`, URL 5 service đích, kết nối Redis, `jwt.secret`, `gateway.token`, `internal.api-key`. |
| `api-gateway/src/test/.../KiemThuBoLocCongApiTest.java` | Unit Test kiểm chứng chặn `/internal/**`, tước header giả mạo, kiểm tra CSRF và JWT filter. |

#### B. Module `user-service/`
| Đường dẫn file | Tác dụng chính |
| :--- | :--- |
| `user-service/src/main/java/com/sportbooking/userservice/UngDungNguoiDung.java` | Class khởi chạy Spring Boot (`@EnableAsync` để gửi OTP chạy nền). |
| `.../cauhinh/BoLocXacThucGateway.java` | Filter bắt buộc mọi request từ ngoài phải có `X-Gateway-Token` hợp lệ, và mọi `/internal/**` phải có `X-Internal-Api-Key`. |
| `.../cauhinh/CauHinhBaoMat.java` | Khai báo `BCryptPasswordEncoder` (mã hóa mật khẩu một chiều) và cấu hình Spring Security stateless. |
| `.../cauhinh/KhoiTaoDuLieuMau.java` | Tự động đọc file `tai-khoan-mac-dinh.json` để seed sẵn các tài khoản mẫu (`ADMIN`, `STAFF`, `CUSTOMER`) khi khởi chạy. |
| `.../dieukhien/DieuKhienXacThuc.java` | Controller `/auth`: `POST /register`, `POST /verify-otp`, `POST /resend-otp`, `POST /login` (set Cookie `access_token` HttpOnly + `XSRF-TOKEN`), `GET /csrf`, `POST /logout` (xóa Cookie + tăng `tokenVersion`). |
| `.../dieukhien/DieuKhienNguoiDung.java` | Controller `/users`: `GET /me` (hồ sơ cá nhân), và nhóm API Admin (`GET /`, `POST /`, `PUT /{id}`, `PATCH /{id}/status`, `DELETE /{id}`). |
| `.../dieukhien/DieuKhienNoiBoNguoiDung.java` | Internal Controller `/internal/v1/users`: `GET /{id}/token-version` (cho `api-gateway` fallback) và `GET /{id}/contact` (trả email/họ tên cho `notification-service` gửi mail). |
| `.../dichvu/DichVuNguoiDung.java` | Nghiệp vụ cốt lõi: đăng ký, tạo & xác minh OTP 5 phút, đăng nhập BCrypt, quản trị user, cập nhật `token_version` trong MySQL đồng bộ lên Redis (`-1` khi bị khóa). |
| `.../dichvu/DichVuJwt.java` | Sinh và phân tích chuỗi JWT (HMAC-SHA256) chứa `userId`, `email`, `role`, `tokenVersion`. |
| `.../dichvu/DichVuEmailOtp.java` | Gửi email mã OTP 6 chữ số qua Gmail SMTP với `@Async` → API `/register` phản hồi <100ms thay vì chờ ~3s. |
| `.../khodulieu/KhoNguoiDung.java`, `KhoMaOtp.java` | Spring Data JPA Repository truy vấn bảng `users` và `otps`. |
| `.../thucthe/NguoiDung.java`, `MaOtp.java`, `VaiTro.java`, `TrangThaiNguoiDung.java` | Entity ánh xạ `users`, `otps` và Enum vai trò (`CUSTOMER`, `STAFF`, `OWNER`, `ADMIN`), trạng thái (`ACTIVE`, `LOCKED`, `PENDING_VERIFICATION`...). |
| `.../dulieu/*.java` (10 DTO) | Các DTO Request/Response chuẩn hóa (`YeuCauDangKy`, `YeuCauDangNhap`, `YeuCauXacMinhOtp`, `YeuCauTaoNguoiDungAdmin`, `YeuCauCapNhatNguoiDungAdmin`, `YeuCauDoiTrangThai`, `TraVeNguoiDung`, `TraVeDangKyOtp`, `TraVeCsrf`, `TraVeLoiChuan`). |
| `.../ngoaile/LoiNghiepVu.java`, `XuLyLoiHeThong.java` | Bắt lỗi tập trung (`@RestControllerAdvice`) trả JSON lỗi chuẩn. |
| `.../db/migration/V1__init_user_schema.sql`, `V2__add_otp_table.sql` | Flyway tạo bảng `users` và `otps`. |
| `user-service/src/test/.../KiemThuXacThuc.java` | Unit/Integration Test luồng đăng ký, xác thực OTP, đăng nhập và khóa phiên. |

### 3.3. Cơ sở dữ liệu (`user_db`) & Khóa ngoại (FK)
- **Schema:** `user_db` — **2 bảng** (Flyway `V1` → `V2`):
  1. `users`: `id` (PK), `email` (`UNIQUE`), `password_hash` (BCrypt), `full_name`, `phone`, `role`, `status`, `token_version`, `created_at`, `updated_at`.
  2. `otps`: `id` (PK), `email`, `otp_code` (6 số), `expires_at` (5 phút), `verified`, `created_at`. Index `(email, verified)`.
- **FK nội bộ:** Không dùng FK vật lý giữa `otps` và `users` vì `otps` tra cứu trực tiếp theo `email` và hỗ trợ gửi lại/hết hạn độc lập.
- **FK chéo service:** **0 FK vật lý.** `users.id` là gốc danh tính được 4 service kia tham chiếu logic qua `owner_id` (`court_db`), `customer_id`/`user_id` (`booking_db`, `payment_db`, `notification_db`).

### 3.4. Mối quan hệ giao tiếp
- **Gateway ↔ Redis:** đọc key `user:token_version:{id}` trên mỗi request cần đăng nhập.
- **User → Redis:** ghi/cập nhật `user:token_version:{id}` khi đăng nhập, đăng xuất hoặc Admin khóa tài khoản (`-1`).
- **Gateway → User (Fallback REST):** `GET /internal/v1/users/{id}/token-version`.
- **Notification → User (Internal REST):** `GET /internal/v1/users/{id}/contact` để lấy email gửi thư xác nhận.

### 3.5. Lời thoại thuyết trình mẫu (Người 1)
> *"Kính chào thầy cô và các bạn, em là Nguyễn Xuân Diệu — trưởng nhóm 7. Em xin trình bày tổng quan kiến trúc và hai module nền tảng do em phụ trách là **API Gateway** và **User Service**.*
> *Hệ thống ESportKing gồm 1 API Gateway ở cổng 8080 và 5 vi dịch vụ nghiệp vụ chạy ở các cổng nội bộ 8081 đến 8085, mỗi dịch vụ sở hữu một schema MySQL riêng biệt và đóng gói trong 10 container Docker.*
> *Ở tầng biên, **api-gateway** dùng Spring Cloud Gateway làm cửa ngõ duy nhất: định tuyến 14 nhóm đường dẫn qua `CauHinhDinhTuyen`, đồng thời bộ lọc `BoLocBaoMatVaCsrf` chặn hoàn toàn đường dẫn nội bộ `/internal/**` từ ngoài vào, tước header giả mạo, áp dụng Rate Limit cho Auth và AI, kiểm tra CSRF Double-Submit và xác thực JWT từ HttpOnly Cookie thông qua Redis.*
> *Phía sau là **user-service** quản lý schema `user_db` gồm 2 bảng `users` và `otps`. Điểm kỹ thuật nổi bật ở đây có hai ý: thứ nhất là đẩy tác vụ gửi mã OTP 6 số qua Gmail SMTP sang luồng nền `@Async` trong `DichVuEmailOtp`, giúp API đăng ký phản hồi dưới 100ms thay vì chờ 3 giây; thứ hai là cơ chế thu hồi phiên tức thì — khi Admin khóa tài khoản, `user-service` cập nhật `token_version = -1` lên Redis và Gateway sẽ chặn ngay request kế tiếp dù JWT chưa hết hạn.*
> *Sau đây em xin mời bạn **Lê Huy Hoàng** trình bày dịch vụ thứ hai là **court-service**."*

---

## 4. NGƯỜI 2 — `court-service` (:8082) — Quản lý Cơ sở, Sân & Bảng giá

> **Người trình bày:** Lê Huy Hoàng *(MSV: 2355010084)* | **Thời lượng gợi ý:** 1.5 phút

### 4.1. Vai trò & Nhiệm vụ
`court-service` là dịch vụ **Master Data (Dữ liệu nền tài nguyên sân)** của toàn hệ thống ESportKing. Service này chịu trách nhiệm quản lý:
- Danh mục **4 bộ môn thể thao thực tế** (`FOOTBALL`, `BADMINTON`, `BASKETBALL`, `TENNIS`) và **10 loại hình sân chuẩn hóa** (`court_type_catalog`: sân 5, sân 7, sân 11, cầu lông PVC/Pro, bóng rổ 5x5/3x3, tennis cứng/đất nện/cỏ).
- **3 cụm cơ sở tại Hà Nội** (Cầu Giấy, Đống Đa, Hà Đông) kèm địa chỉ, tọa độ và danh mục tiện ích (`amenities` như bãi đỗ xe, wifi, căng tin, phòng tắm...).
- **30 sân thi đấu vật lý** (`courts`) với mã sân chuẩn hóa (`BD-CS1-01`...`TN-CS3-03`), sức chứa, giá cơ bản, thời lượng đặt tối đa, ảnh sân, khung giờ mở cửa `06:00–22:30` theo từng thứ trong tuần (`operating_hours`) và **quy tắc giá theo khung giờ vàng** (`price_rules`).
- Cung cấp **API nội bộ cấu hình sân** (cả đơn lẻ lẫn theo lô `batch-configuration`) cho `booking-service` kiểm tra tính hợp lệ và tính giá thời gian thực.

### 4.2. Chi tiết từng file mã nguồn (Ở đâu & Tác dụng gì)

| Nhóm | Đường dẫn file (`court-service/src/main/...`) | Tác dụng cụ thể |
| :--- | :--- | :--- |
| **Khởi chạy & Cấu hình** | `.../courtservice/UngDungSanTheThao.java` | Class chính khởi chạy Spring Boot trên port `8082`. |
| | `.../cauhinh/BoLocXacThucGateway.java` | Filter xác thực bắt buộc request công khai phải đi qua Gateway (`X-Gateway-Token`), request nội bộ phải có `X-Internal-Api-Key`, đồng thời nạp `X-User-Id` & `X-User-Role`. |
| | `.../cauhinh/KhoiTaoDuLieuSanMau.java` | Component hỗ trợ đảm bảo dữ liệu mẫu cơ sở/sân đồng bộ khi khởi động (bổ trợ cho Flyway). |
| **Controller (API)** | `.../dieukhien/DieuKhienCumSan.java` | REST `/venues`: `GET /venues` (tìm kiếm/lọc cụm sân), `GET /venues/{id}` (chi tiết kèm danh sách sân & tiện ích), `GET /venues/court-types`, `GET /venues/amenities`, `GET /venues/my-venues`, và nhóm CRUD quản trị (`POST`, `PUT /{id}`, `PATCH /{id}/status`). |
| | `.../dieukhien/DieuKhienSanCon.java` | REST quản lý sân con (Admin/Owner): `POST /venues/{venueId}/courts` (tạo sân), `PUT /courts/{id}` (sửa thông tin/giá gốc), `PATCH /courts/{id}/status` (đóng/mở bảo trì sân), `PUT /courts/{id}/operating-hours` (cập nhật giờ mở cửa), `PUT /courts/{id}/price-rules` (cập nhật bảng giá giờ vàng). |
| | `.../dieukhien/DieuKhienMonTheThao.java` | REST `/sports`: `GET /sports` (lấy danh sách bộ môn) và `GET /sports/{sportCode}/court-types` (lấy các loại hình sân thuộc từng môn). |
| | `.../dieukhien/DieuKhienNoiBoSan.java` | **Internal REST `/internal/v1/courts`**: `GET /{courtId}/booking-configuration?date=...` (trả đầy đủ thông tin sân, giờ mở cửa theo thứ, quy tắc giá giờ vàng cho 1 sân) và `GET /batch-configuration?courtIds=...&date=...` (lấy cấu hình hàng loạt nhiều sân trong 1 lần gọi để chống lỗi N+1 query cho `booking-service`). |
| **Service (Nghiệp vụ)** | `.../dichvu/DichVuCumSan.java` | Xử lý tìm kiếm, lọc cụm sân theo quận/bộ môn, kiểm tra quyền sở hữu `owner_id` / `ADMIN`, gắn tiện ích `venue_amenities`, quản lý trạng thái cụm sân. |
| | `.../dichvu/DichVuSanCon.java` | Xử lý CRUD sân con, validate quy tắc giá không chồng lấn/hợp lệ, validate giờ mở cửa, và tổng hợp đối tượng `TraVeCauHinhDatSan` cho API nội bộ (chọn đúng `operating_hours` theo ngày trong tuần và lọc `price_rules` đang hiệu lực tại ngày `date`). |
| **Repository (JPA)** | `.../khodulieu/KhoCumSan.java`, `KhoSanCon.java`, `KhoLoaiTheThao.java`, `KhoLoaiHinhSanCatalog.java`, `KhoKhungGioHoatDong.java`, `KhoQuyTacGia.java`, `KhoTienIch.java` | 7 Spring Data JPA Repository truy vấn 8 bảng trong `court_db` (bao gồm các truy vấn theo `venueId`, `courtId`, `status`, `dayOfWeek`, ngày hiệu lực giá). |
| **Entity & Enum** | `.../thucthe/CumSan.java`, `SanCon.java`, `LoaiTheThao.java`, `LoaiHinhSanCatalog.java`, `KhungGioHoatDong.java`, `QuyTacGia.java`, `TienIch.java`, `TrangThaiCumSan.java`, `TrangThaiSanCon.java` | Ánh xạ trực tiếp các bảng trong `court_db`, bao gồm quan hệ `@ManyToMany` giữa `CumSan` và `TienIch` qua bảng trung gian `venue_amenities`. |
| **DTO & Exception** | `.../dulieu/*.java` (13 file DTO: `TraVeCauHinhDatSan`, `TraVeCumSan`, `TraVeSanCon`, `TraVeLoaiHinhSanCatalog`, `TraVeTienIch`, `TraVeLoiChuan`, `YeuCauTaoCumSan`, `YeuCauCapNhatCumSan`, `YeuCauTaoSanCon`, `YeuCauCapNhatSanCon`, `YeuCauDoiTrangThaiSan`, `YeuCauKhungGioHoatDong`, `YeuCauQuyTacGia`) + `.../ngoaile/LoiNghiepVu.java`, `XuLyLoiHeThong.java` | Chuẩn hóa JSON đầu vào/đầu ra với Bean Validation và xử lý ngoại lệ thống nhất. |
| **Flyway & Test** | `.../db/migration/V1` → `V6` (`V1__init_court_schema.sql`, `V2__fix_day_of_week_type.sql`, `V3__court_type_catalog_and_refactor.sql`, `V4__update_max_duration_minutes.sql`, `V5__seed_30_real_courts_and_venues.sql`, `V6__cleanup_legacy_courts_and_sports.sql`) + `src/test/.../KiemThuPhanLoaiSan.java` | Quản lý phiên bản schema, seed 3 cơ sở & 30 sân thực tế, dọn dẹp dữ liệu cũ thừa và unit test phân loại sân. |

### 4.3. Cơ sở dữ liệu (`court_db`) & Chi tiết Khóa ngoại (FK)
- **Schema:** `court_db` — **8 bảng** (Flyway `V1` → `V6`):
  1. `sport_types` (`id`, `code` UNIQUE, `name`) — 4 bộ môn thực tế (`FOOTBALL`, `BADMINTON`, `BASKETBALL`, `TENNIS`).
  2. `court_type_catalog` (`id`, `sport_type_id`, `code` UNIQUE, `name`, `config_type`, `surface`, `environment`, `default_capacity`, `dimensions`) — 10 chuẩn loại hình sân.
  3. `venues` (`id`, `owner_id`, `name`, `address`, `district`, `latitude`, `longitude`, `description`, `status`, timestamps) — 3 cơ sở Hà Nội.
  4. `courts` (`id`, `venue_id`, `sport_type_id`, `court_type_id`, `name`, `court_code`, `image_url`, `capacity`, `base_price`, `currency`, `max_duration_minutes`, `status`, timestamps) — 30 sân vật lý. Có `UNIQUE KEY uk_court_venue_name (venue_id, name)`.
  5. `operating_hours` (`id`, `court_id`, `day_of_week`, `open_time`, `close_time`) — `UNIQUE KEY uk_operating_court_day (court_id, day_of_week)`.
  6. `price_rules` (`id`, `court_id`, `effective_from`, `effective_to`, `start_time`, `end_time`, `unit_price`, `priority`, `status`) — quy tắc phụ phí giờ vàng/khung giờ đặc biệt.
  7. `amenities` (`id`, `code` UNIQUE, `name`, `icon`) — danh mục tiện ích.
  8. `venue_amenities` (`venue_id`, `amenity_id` — PK ghép) — bảng nối N-N giữa cơ sở và tiện ích.

- **Khóa ngoại (FK) NỘI BỘ trong `court_db`:** *(Đặc biệt chú ý: `court_db` LÀ schema duy nhất có khai báo 4 `FOREIGN KEY` vật lý nội bộ!)*
  1. `court_type_catalog.sport_type_id` → `REFERENCES sport_types(id)` (`fk_catalog_sport`)
  2. `courts.court_type_id` → `REFERENCES court_type_catalog(id)` (`fk_courts_catalog`)
  3. `venue_amenities.venue_id` → `REFERENCES venues(id) ON DELETE CASCADE` (`fk_va_venue`)
  4. `venue_amenities.amenity_id` → `REFERENCES amenities(id) ON DELETE CASCADE` (`fk_va_amenity`)
  - Còn `courts.venue_id`, `operating_hours.court_id`, `price_rules.court_id` dùng liên kết logic kèm `INDEX`/`UNIQUE` để linh hoạt khi migrate/bảo trì dữ liệu.

- **Liên kết CHÉO SERVICE (KHÔNG FK vật lý):**
  - `venues.owner_id` → tham chiếu logic tới `user_db.users(id)`.
  - `courts.id` và `courts.court_code` → được `booking_db` (`bookings.court_id`, `active_slot_locks.court_id`, `service_requests.court_id`, `user_favorites.court_code`) tham chiếu logic.

### 4.4. Mối quan hệ giao tiếp với các Service khác
- **Ai gọi vào `court-service`?**
  1. **`api-gateway` (:8080):** chuyển tiếp 3 nhóm route công khai/quản trị `/api/v1/sports/**`, `/api/v1/venues/**`, `/api/v1/courts/**`.
  2. **`booking-service` (:8083):** gọi **đồng bộ qua Internal REST** (kèm `X-Internal-Api-Key`) tới:
     - `GET /internal/v1/courts/{courtId}/booking-configuration?date={date}` — khi khách xem lịch trống, xem báo giá hoặc tạo đơn đặt sân.
     - `GET /internal/v1/courts/batch-configuration?courtIds={ids}&date={date}` — khi cần lấy thông tin nhiều sân cùng lúc (tránh gọi lẻ nhiều lần).
- **`court-service` có gọi sang service nào khác không?**
  - **KHÔNG!** `court-service` là dịch vụ **độc lập hoàn toàn (leaf service / downstream)**, không gọi REST sang service khác, không phụ thuộc RabbitMQ hay Redis. Nhờ vậy, kể cả khi Booking/Payment/RabbitMQ gặp sự cố, khách vẫn duyệt xem 30 sân và bảng giá bình thường.

### 4.5. Luồng xử lý chính
1. **Tra cứu & Lọc sân (Customer):** Frontend gọi `GET /api/v1/venues` hoặc `/sports` → Gateway → `DieuKhienCumSan` → `DichVuCumSan` truy vấn `court_db` trả về danh sách cơ sở, sân, ảnh và tiện ích.
2. **Cung cấp cấu hình tính giá cho Booking:** `booking-service` gọi `GET /internal/v1/courts/{id}/booking-configuration?date=YYYY-MM-DD` → `DichVuSanCon` kiểm tra sân có đang `ACTIVE`, lấy giờ mở cửa đúng thứ trong tuần (`operating_hours`) và danh sách `price_rules` đang có hiệu lực theo `priority`, trả về JSON `TraVeCauHinhDatSan`.
3. **Quản trị sân & giá (Admin):** Admin cập nhật giá cơ bản, trạng thái bảo trì sân hoặc khung giờ vàng qua `DieuKhienSanCon` → lưu thẳng vào `court_db`, có hiệu lực ngay với mọi yêu cầu báo giá tiếp theo của `booking-service`.

### 4.6. Lời thoại thuyết trình mẫu (Người 2)
> *"Em chào thầy cô và các bạn, em là Lê Huy Hoàng, phụ trách **court-service** chạy ở cổng 8082.*
> *Nhiệm vụ của `court-service` là quản lý toàn bộ dữ liệu gốc về tài nguyên sân bãi của ESportKing: gồm 3 cụm cơ sở tại Cầu Giấy, Đống Đa, Hà Đông, 30 sân thi đấu thuộc 4 bộ môn thực tế, cùng danh mục tiện ích, giờ mở cửa từ 06:00 đến 22:30 và bảng quy tắc giá giờ vàng.*
> *Về mã nguồn, em tổ chức theo đúng 3 lớp chuẩn: 4 Controller gồm `DieuKhienCumSan`, `DieuKhienSanCon`, `DieuKhienMonTheThao` phục vụ người dùng/Admin, và đặc biệt là `DieuKhienNoiBoSan` mở 2 API nội bộ `/internal/v1/courts/{courtId}/booking-configuration` và `/batch-configuration` bảo vệ bằng `X-Internal-Api-Key` để `booking-service` lấy đơn giá và giờ hoạt động.*
> *Về cơ sở dữ liệu `court_db`, gồm 8 bảng quản lý qua 6 bản Flyway từ V1 đến V6. Trong nội bộ `court_db`, em có đặt 4 khóa ngoại vật lý ràng buộc chặt danh mục loại hình sân (`court_type_catalog` ↔ `sport_types` ↔ `courts`) và bảng nối tiện ích `venue_amenities` có `ON DELETE CASCADE`. Còn với `user_db`, cột `venues.owner_id` chỉ tham chiếu logic, không đặt FK chéo database để giữ tính độc lập.*
> *Một điểm mạnh kiến trúc của `court-service` là đây là dịch vụ độc lập ở tầng lá — không gọi sang service nào khác — nên luôn đảm bảo tốc độ cao và ổn định để khách tra cứu sân mọi lúc.*
> *Tiếp theo, em xin mời bạn **Lê Quang Trung** trình bày phần lõi nghiệp vụ là **booking-service**."*

### 4.7. Câu hỏi Q&A hay gặp cho Người 2
- **Hỏi:** *Tại sao lại có thêm API `/batch-configuration`?*  
  **Đáp:** Để khi `booking-service` hiển thị danh sách nhiều đơn hoặc kiểm tra nhiều sân, chỉ cần 1 lời gọi HTTP lấy cấu hình hàng loạt thay vì lặp gọi từng sân một (tránh bài toán N+1 network call).
- **Hỏi:** *Khi Admin sửa giá giờ vàng trong `court-service` thì các đơn đã đặt trước đó có bị đổi tiền không?*  
  **Đáp:** Không ạ. `court-service` chỉ cung cấp bảng giá hiện hành; khi tạo đơn, `booking-service` đã chụp cứng (snapshot) từng dòng giá vào bảng `booking_price_lines` bên `booking_db`.

---

## 5. NGƯỜI 3 — `booking-service` (:8083) — Lõi Đặt sân, Chống trùng, QR, AI & Phục vụ

> **Người trình bày:** Lê Quang Trung *(MSV: 2355010200)* | **Thời lượng gợi ý:** 2 phút *(đây là service trung tâm, nhiều nghiệp vụ nhất)*

### 5.1. Vai trò & Nhiệm vụ
`booking-service` là **trái tim điều phối nghiệp vụ (Orchestrator)** của toàn hệ thống ESportKing, đảm nhận 6 mảng lớn:
1. **Tra cứu lịch trống & Báo giá real-time:** chia ngày thành lưới slot 30 phút (`06:00–22:30`), tách giá giờ thường/giờ vàng từ `court-service`, áp dụng **8 mã Voucher công khai + 4 mã Voucher đổi điểm thành viên**.
2. **Đặt giữ chỗ 10 phút & Chống đặt trùng tuyệt đối:** chống bấm đúp bằng `Idempotency-Key` + hash SHA-256; khóa cứng từng ô 30 phút trong bảng `active_slot_locks`.
3. **Vòng đời đơn & Hủy hoàn tiền 2 pha (Saga):** `PENDING_PAYMENT` → `CONFIRMED` → `CHECKED_IN` → `COMPLETED` (hoặc `EXPIRED` / `REFUND_PENDING` → `CANCELLED_REFUNDED`).
4. **Check-in QR bảo mật HMAC-SHA256 & Trả sân:** ký/xác thực token vé QR bằng so sánh hằng thời gian, đối chiếu cơ sở trực ban `stationVenueId` cảnh báo khách đi nhầm sân.
5. **Phục vụ tại sân, Thành viên & Sân yêu thích:** khách đang `CHECKED_IN` gọi nước/dụng cụ báo về quầy Staff; tích điểm đổi voucher hạng Đồng/Bạc/Vàng/Kim Cương; lưu sân yêu thích đồng bộ đa thiết bị.
6. **Trợ lý AI Lai (Google Gemini) + Bảo vệ chống tấn công:** lọc regex chặn Prompt/SQL Injection ở đầu vào và che khóa bí mật ở đầu ra.

### 5.2. Chi tiết từng file mã nguồn (Ở đâu & Tác dụng gì)

| Nhóm | Đường dẫn file (`booking-service/src/main/...`) | Tác dụng cụ thể |
| :--- | :--- | :--- |
| **Khởi chạy, Cấu hình & Bảo mật** | `.../bookingservice/UngDungDatSan.java` | Class khởi chạy Spring Boot (`@EnableScheduling` cho 2 tác vụ nền 15s và 30s). |
| | `.../cauhinh/BoLocXacThucGateway.java` | Kiểm tra `X-Gateway-Token` / `X-Internal-Api-Key` và nạp thông tin người dùng từ header Gateway. |
| | `.../cauhinh/CauHinhRabbitMq.java` | Khai báo exchange `sportbooking.notification.exchange` và `Jackson2JsonMessageConverter` để phát sự kiện thông báo. |
| | `.../cauhinh/ThongTinCoSoUtil.java` | Tiện ích ánh xạ thông tin 3 cụm cơ sở Hà Nội (tên, địa chỉ) phục vụ hiển thị vé & đối chiếu quầy trực. |
| | `.../baomat/CheckinSecurityUtil.java` | Sinh và xác thực mã vé QR bằng chữ ký **HMAC-SHA256** (`MessageDigest.isEqual` chống timing attack), kiểm tra thời hạn token (`400 TOKEN_EXPIRED`). |
| **Controller (API)** | `.../dieukhien/DieuKhienDatSan.java` | REST chính: `GET /vouchers/available`, `POST /bookings/preview` (báo giá), `POST /bookings` (đặt giữ chỗ kèm `Idempotency-Key`), `GET /bookings/me`, `GET /bookings/{id}`, `POST /bookings/{id}/cancel` (hủy hoàn tiền), `POST /bookings/checkin` (quét QR), `POST /bookings/{id}/complete` (trả sân), `GET /bookings/station` (bảng đơn cho Staff), `GET /admin/bookings`, `GET /admin/statistics/bookings`. |
| | `.../dieukhien/DieuKhienKhaDung.java` | REST `GET /availability`: trả lưới khung giờ 30 phút (trống / đã khóa / quá giờ) của sân theo ngày. |
| | `.../dieukhien/DieuKhienNoiBoDatSan.java` | **Internal REST `/internal/v1/bookings`**: `GET /{id}/payable-summary` (trả tổng tiền, trạng thái, hạn giữ chỗ cho `payment-service`) và `POST /{id}/payment-confirmation` (nhận xác nhận đã thu tiền để chuyển đơn sang `CONFIRMED`). |
| | `.../dieukhien/DieuKhienYeuCauDichVu.java` | REST `/bookings/{bookingId}/service-requests`, `GET /bookings/service-requests`, `GET /bookings/service-requests/me`, `PATCH /bookings/service-requests/{id}/status` — phục vụ gọi nước/dụng cụ tại sân. |
| | `.../dieukhien/DieuKhienThanhVienVaYeuThich.java` | REST `/vouchers/me`, `POST /vouchers/me/save`, `POST /vouchers/me/redeem` (đổi điểm lấy voucher), `GET /bookings/favorites`, `POST /bookings/favorites/toggle`. |
| | `.../dieukhien/DieuKhienTroLyAi.java` | REST `POST /bookings/assistant/chat` — cổng gọi Trợ lý AI tư vấn đặt sân. |
| **Service (Nghiệp vụ & Giao tiếp)** | `.../dichvu/DichVuDatSan.java` | Lõi nghiệp vụ: tạo đơn (kiểm tra idempotency → tách ô 30p → ghi `active_slot_locks` → lưu `bookings`, `booking_slots`, `booking_price_lines`), xác nhận thanh toán, hủy đơn hoàn tiền 2 pha (≥12h hoàn 100%, 5–12h hoàn 80%, <5h hoàn 50%, đã vào giờ chơi trả `409`), check-in QR, trả sân giải phóng khóa. |
| | `.../dichvu/DichVuTinhGiaVaKiemTraSan.java` | Tách logic kiểm tra quy tắc đặt sân (tối thiểu 60p, đặt trước ≥15p, trong giờ mở cửa), tính giá từng slot 30p theo `price_rules` giờ vàng và tính giảm giá Voucher. |
| | `.../dichvu/DichVuKhaDung.java` | Kết hợp cấu hình giờ mở cửa từ `court-service` với danh sách khóa trong `active_slot_locks` để vẽ lưới 30p. |
| | `.../dichvu/TacVuKiemTraHetHan.java` | **2 Scheduler chạy ngầm:** (1) `@Scheduled(fixedDelay = 15000)` quét đơn `PENDING_PAYMENT` quá 10 phút → chuyển `EXPIRED`, xóa `active_slot_locks` và báo `payment-service` hủy giao dịch chờ; (2) `@Scheduled(fixedDelay = 30000)` lấy tối đa 20 đơn `REFUND_PENDING` cũ nhất gọi lại `payment-service` hoàn tiền nếu trước đó lỗi mạng. |
| | `.../dichvu/DichVuThanhVienVaYeuThich.java` | Tính điểm tích lũy theo hạng thành viên, lưu/đổi voucher vào `user_vouchers` và bật/tắt sân yêu thích trong `user_favorites`. |
| | `.../dichvu/DichVuTroLyAi.java` | Gọi **Google Gemini API** (có model chính + fallback model), áp dụng `DANGEROUS_INPUT_PATTERN` chặn Prompt/SQL Injection và lọc ẩn secret ở phản hồi. |
| | `.../dichvu/DichVuGoiSanNoiBo.java` | Client gọi REST nội bộ sang `court-service` (`/booking-configuration` & `/batch-configuration`). |
| | `.../dichvu/DichVuGoiThanhToanNoiBo.java` | Client gọi REST nội bộ sang `payment-service` (`/reject-pending` khi đơn hết hạn & `/refund` khi khách hủy sân). |
| | `.../dichvu/DichVuGoiThongBaoNoiBo.java` | Phát sự kiện thông báo qua **RabbitMQ** (`sportbooking.notification.exchange`); nếu RabbitMQ sập thì tự bắt lỗi và **Fallback gọi REST** `POST /internal/v1/notifications` sang `notification-service`. |
| **Repository (9 file)** | `.../khodulieu/KhoDonDatSan.java`, `KhoKhungGioDat.java`, `KhoKhoaKhungGio.java`, `KhoDongGiaDat.java`, `KhoTranhTrungYeuCau.java`, `KhoMaUuDai.java`, `KhoYeuCauDichVuTaiSan.java`, `KhoVoucherNguoiDung.java`, `KhoSanYeuThich.java` | Truy vấn JPA cho toàn bộ 9 bảng trong `booking_db`. |
| **Entity & Enum (10 file)** | `.../thucthe/DonDatSan.java`, `KhungGioDat.java`, `KhoaKhungGio.java`, `DongGiaDat.java`, `TranhTrungYeuCau.java`, `MaUuDai.java`, `YeuCauDichVuTaiSan.java`, `VoucherNguoiDung.java`, `SanYeuThichNguoiDung.java`, `TrangThaiDonDat.java` | Ánh xạ 9 bảng dữ liệu và Enum vòng đời trạng thái đơn. |
| **DTO, Exception, Migration & Test** | `.../dulieu/*.java` (9 DTO), `.../ngoaile/*`, `db/migration/V1` → `V7` (7 script Flyway), và 3 bộ test: `KiemThuChongDatTrung.java`, `KiemThuBaoMatAiVaCheckinTest.java`, `KiemThuThanhVienVaYeuThichTest.java` | Kiểm chứng chống đặt trùng đồng thời, bảo mật AI/QR Check-in và tính năng thành viên. |

### 5.3. Cơ sở dữ liệu (`booking_db`) & Chi tiết Khóa ngoại (FK)
- **Schema:** `booking_db` — **9 bảng** (Flyway `V1` → `V7`; gồm 7 bảng lõi `V1–V5` + 2 bảng thành viên/yêu thích mở rộng ở `V7`):
  1. `bookings`: `id` (PK), `customer_id`, `court_id`, `booking_date`, `start_slot`, `end_slot`, `total_amount`, `currency`, `status`, `expired_at`, `checked_in_at`, timestamps.
  2. `booking_slots`: chi tiết từng ô 30p của đơn (`UNIQUE(booking_id, slot_start)`).
  3. `booking_price_lines`: snapshot giá từng ô 30p lúc đặt (`UNIQUE(booking_id, slot_start)`).
  4. `active_slot_locks`: **bảng khóa giữ sân đang có hiệu lực** — có **`UNIQUE KEY uk_active_slot_lock (court_id, booking_date, slot_start)`**. Chỉ lưu slot đang chiếm (`PENDING_PAYMENT`, `CONFIRMED`, `CHECKED_IN`); khi `EXPIRED`/`CANCELLED`/`COMPLETED` sẽ xóa ngay để mở bán lại sân!
  5. `booking_idempotency`: chống tạo đơn trùng — **`UNIQUE KEY uk_customer_idempotency (customer_id, idempotency_key)`** + `request_hash` (SHA-256).
  6. `vouchers`: kho 12 mã giảm giá (8 mã công khai `V4` + 4 mã đổi điểm thành viên `V6`).
  7. `service_requests`: yêu cầu gọi nước/áo bib/dụng cụ tại sân (`booking_id`, `venue_id`, `court_id`, `customer_id`, `items`, `total_amount`, `status`).
  8. `user_vouchers` *(V7)*: kho voucher đã lưu & lịch sử đổi điểm của từng user.
  9. `user_favorites` *(V7)*: danh sách sân yêu thích (`UNIQUE(user_id, court_code)`).

- **Khóa ngoại (FK) NỘI BỘ:** Không đặt `FOREIGN KEY` vật lý trong SQL mà quản lý nhất quán bằng `@Transactional` kết hợp `INDEX` + `UNIQUE KEY` (`booking_id` trong 5 bảng con trỏ logic về `bookings.id`; `user_vouchers.voucher_code` trỏ về `vouchers.code`). Lý do: xóa/giải phóng `active_slot_locks` nhanh và tránh khóa chéo deadlock khi ghi đồng thời cao.
- **Liên kết CHÉO SERVICE (KHÔNG FK vật lý):**
  - `customer_id`, `user_id` → tham chiếu logic `user_db.users(id)`
  - `court_id`, `venue_id`, `court_code` → tham chiếu logic `court_db.courts(id)` / `venues(id)` / `courts(court_code)`
  - `bookings.id` → được `payment_db` (`payment_transactions.booking_id`, `refunds.booking_id`) tham chiếu logic.

### 5.4. Mối quan hệ giao tiếp với các Service khác
- **Gọi đi (Outbound):**
  1. **→ `court-service` (REST đồng bộ):** lấy giờ mở cửa & bảng giá (`DichVuGoiSanNoiBo`).
  2. **→ `payment-service` (REST đồng bộ):** báo hủy giao dịch pending khi hết hạn 10 phút và gọi hoàn tiền về Ví khi khách hủy đơn (`DichVuGoiThanhToanNoiBo`).
  3. **→ `RabbitMQ` → `notification-service` (Bất đồng bộ + Fallback REST):** bắn thông báo đặt sân, check-in, hủy hoàn tiền, yêu cầu phục vụ tại sân (`DichVuGoiThongBaoNoiBo`).
  4. **→ Google Gemini API (HTTPS ngoài):** Trợ lý AI tư vấn (`DichVuTroLyAi`).
- **Được gọi vào (Inbound):**
  1. **`api-gateway`:** 5 nhóm route (`/availability/**`, `/vouchers/**`, `/bookings/**`, `/admin/bookings/**`, `/admin/statistics/bookings/**`).
  2. **`payment-service` (REST đồng bộ):** gọi `GET /internal/v1/bookings/{id}/payable-summary` (lấy số tiền & kiểm tra còn hạn) và `POST /internal/v1/bookings/{id}/payment-confirmation` (chuyển trạng thái sang `CONFIRMED`).

### 5.5. Lời thoại thuyết trình mẫu (Người 3)
> *"Em chào thầy cô và các bạn, em là Lê Quang Trung, phụ trách **booking-service** ở cổng 8083 — trung tâm điều phối nghiệp vụ đặt sân của hệ thống.*
> *Toàn bộ mã nguồn em tách rõ thành 6 Controller và các Service chuyên biệt như `DichVuDatSan`, `DichVuTinhGiaVaKiemTraSan`, `DichVuKhaDung`, `TacVuKiemTraHetHan`, `CheckinSecurityUtil`, `DichVuTroLyAi` và 3 lớp Client gọi nội bộ sang Court, Payment và Notification.*
> *Điểm kỹ thuật quan trọng nhất ở `booking_db` là hai khóa duy nhất chống lỗi đồng thời: thứ nhất là bảng `active_slot_locks` đặt `UNIQUE KEY` trên bộ ba `(court_id, booking_date, slot_start)` — khi nhiều người bấm đặt cùng 1 sân 1 giờ, MySQL lập tức chặn bản ghi trùng và trả mã `409 SLOT_UNAVAILABLE`; thứ hai là bảng `booking_idempotency` chống bấm đúp tạo 2 đơn.*
> *Về giao tiếp liên dịch vụ, `booking-service` không đặt khóa ngoại chéo database mà gọi REST nội bộ sang `court-service` để lấy giá giờ vàng, tương tác hai chiều với `payment-service` theo cơ chế hoàn tiền 2 pha — Pha 1 đổi sang `REFUND_PENDING` và xóa khóa mở sân ngay lập tức, Pha 2 mới gọi Payment hoàn tiền về Ví, nếu đứt mạng thì tác vụ nền 30 giây trong `TacVuKiemTraHetHan` sẽ tự thử lại. Ngoài ra còn tác vụ 15 giây tự hủy đơn quá hạn 10 phút, xác thực vé QR bằng chữ ký HMAC-SHA256 chống giả mạo và Trợ lý AI Gemini có bộ lọc chặn Prompt Injection.*
> *Sau đây em xin mời bạn **Trần Văn Bảo** trình bày dòng tiền trong **payment-service**."*

### 5.6. Câu hỏi Q&A hay gặp cho Người 3
- **Hỏi:** *Tại sao tách bảng `active_slot_locks` riêng mà không đặt `UNIQUE` thẳng lên bảng `bookings`?*  
  **Đáp:** Vì 1 sân 1 khung giờ có thể bị hủy hoặc hết hạn rồi người khác đặt lại! Nếu đặt `UNIQUE` trên `bookings` sẽ không cho đặt lại khung giờ từng bị hủy. Tách `active_slot_locks` giúp chỉ khóa những đơn đang hoạt động; khi hủy/hết hạn/trả sân chỉ cần xóa dòng trong `active_slot_locks` là mở bán lại ngay mà vẫn giữ nguyên lịch sử trong `bookings`.
- **Hỏi:** *Nếu khách hủy sân lúc `payment-service` đang sập thì sao?*  
  **Đáp:** Sân vẫn được mở khóa ngay ở Pha 1, đơn giữ trạng thái `REFUND_PENDING`, và scheduler 30 giây trong `TacVuKiemTraHetHan` sẽ tự gọi lại `payment-service` khi service phục hồi (bên Payment có kiểm tra `REFUNDED` nên không bị hoàn đúp).

---

## 6. NGƯỜI 4 — `payment-service` (:8084) — Thanh toán 3 kênh, Ví SportPay, Hoàn tiền & Hóa đơn PDF

> **Người trình bày:** Trần Văn Bảo | **Thời lượng gợi ý:** 1.5–2 phút

### 6.1. Vai trò & Nhiệm vụ
`payment-service` quản lý **toàn bộ dòng tiền & đối soát tài chính** của hệ thống ESportKing, gồm 5 trụ cột:
1. **Thanh toán 3 kênh:** chuyển khoản **VietQR Techcombank chuẩn EMVCo** (sinh mã QR + quét ảnh/mã QR xác nhận), thẻ **Visa/Mastercard (demo)**, và **Ví điện tử nội bộ SportPay**.
2. **Tích hợp Ví SportPay trong cùng `payment-service`:** giúp nạp tiền, rút tiền, thanh toán trừ ví, hoàn tiền và ghi sổ cái (`balance_before` / `balance_after`) nằm gọn trong **1 giao dịch ACID cục bộ**, dùng khóa bi quan `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) chặn tuyệt đối race condition âm ví.
3. **Bù trừ & Đối soát tự động khi lỗi mạng:** thanh toán xong mới gọi `booking-service` ở ngoài giao dịch DB; nếu đơn đã hết hạn 10 phút thì **tự bù trừ hoàn tiền lại ví** (`REJECTED_EXPIRED`); nếu đứt mạng thì ghi `payment_reconciliations` để worker `TacVuDoiSoatThanhToan` (30 giây/lần) tự đối soát lại.
4. **Hoàn tiền khi hủy sân (Idempotent):** nhận lệnh từ `booking-service`, kiểm tra chưa `REFUNDED` để chống hoàn 2 lần, cộng tiền thẳng vào Ví SportPay và ghi bảng `refunds`.
5. **Xuất & Lưu trữ Hóa đơn PDF tiếng Việt:** sinh mã hóa đơn `invoice_code` duy nhất (`HD-...`), tạo file PDF bằng OpenPDF, kiểm tra chủ đơn (`customerId`) chống IDOR và chặn Path Traversal (`../`) khi tải hóa đơn.

### 6.2. Chi tiết từng file mã nguồn (Ở đâu & Tác dụng gì)

| Nhóm | Đường dẫn file (`payment-service/src/main/...`) | Tác dụng cụ thể |
| :--- | :--- | :--- |
| **Khởi chạy & Cấu hình** | `.../paymentservice/UngDungThanhToan.java` | Class khởi chạy Spring Boot (`@EnableScheduling` cho worker đối soát 30s). |
| | `.../cauhinh/BoLocXacThucGateway.java` | Xác thực `X-Gateway-Token` / `X-Internal-Api-Key`, nạp `X-User-Id` & `X-User-Role`. |
| | `.../cauhinh/CauHinhRabbitMq.java` | Cấu hình RabbitMQ exchange `sportbooking.notification.exchange` & JSON converter. |
| **Controller (API)** | `.../dieukhien/DieuKhienThanhToan.java` | REST thanh toán & hóa đơn: `POST /payments` (khởi tạo giao dịch), `POST /payments/{id}/simulate-success`, `POST /payments/{id}/simulate-failure`, `POST /payments/{id}/retry`, `GET /payments/booking/{bookingId}`, `GET /payments/{id}/invoice` & `GET /payments/booking/{bookingId}/invoice` (tải PDF có check quyền chủ đơn), `GET /admin/payments`, `GET /admin/statistics/revenue` (bảng đối soát doanh thu thực nhận). |
| | `.../dieukhien/DieuKhienVi.java` | REST Ví SportPay `/payments/wallet`: `GET /` (số dư + lịch sử sổ cái), `POST /topup` (nạp demo có giới hạn mức trần), `POST /withdraw` (rút tiền), `POST /pay` (thanh toán đơn bằng số dư ví). |
| | `.../vietqr/DieuKhienVietQR.java` | REST VietQR `/payments`: `GET /{id}/vietqr` (sinh payload + ảnh QR Techcombank), `POST /vietqr/scan` & `POST /vietqr/scan-file` (quét mã/upload ảnh QR xác nhận chuyển khoản). |
| | `.../dieukhien/DieuKhienNoiBoThanhToan.java` | **Internal REST `/internal/v1/payments`**: `POST /booking/{bookingId}/reject-pending` (hủy giao dịch đang chờ khi Booking hết hạn 10 phút) và `POST /booking/{bookingId}/refund` (thực hiện hoàn tiền về Ví SportPay khi khách hủy đơn). |
| **Service (Nghiệp vụ & Giao tiếp)** | `.../dichvu/DichVuThanhToan.java` | Xử lý tạo giao dịch (gọi `booking-service` lấy `payable-summary` để xác thực đúng số tiền), xử lý kết quả thanh toán, đối soát trạng thái, bù trừ hoàn ví nếu đơn hết hạn (`REJECTED_EXPIRED`), xử lý hoàn tiền chống hoàn đúp, và tính toán thống kê doanh thu gộp/hoàn/thực nhận cho Admin. |
| | `.../dichvu/DichVuVi.java` | Quản lý Ví SportPay: tự tạo ví nếu chưa có, dùng khóa bi quan **`PESSIMISTIC_WRITE`** trên `wallets` cho mọi thao tác nạp/rút/trừ/hoàn, ghi sổ cái đầy đủ `balance_before` và `balance_after` vào `wallet_transactions`. |
| | `.../dichvu/DichVuGoiDatSanNoiBo.java` | Client REST nội bộ gọi sang `booking-service`: `GET /internal/v1/bookings/{id}/payable-summary` và `POST /internal/v1/bookings/{id}/payment-confirmation`. |
| | `.../dichvu/DichVuGoiThongBaoNoiBo.java` | Bắn sự kiện biến động ví / thanh toán thành công / hoàn tiền qua RabbitMQ (có Fallback REST sang `notification-service`). |
| **VietQR, Hóa đơn PDF & Scheduler** | `.../vietqr/CauHinhNganHangTechcombank.java`, `DichVuVietQR.java`, `TraVeVietQR.java` | Sinh chuỗi QR chuẩn EMVCo (CRC16) gắn mã đơn và số tiền chính xác của Techcombank, giải mã ảnh QR tải lên. |
| | `.../hoadon/DichVuXuatHoaDonPdf.java`, `DichVuLuuTruHoaDon.java`, `LuuTruHoaDonLocal.java` | Tạo hóa đơn PDF tiếng Việt (OpenPDF + font Unicode), cấp `invoice_code` duy nhất, lưu file vào thư mục `invoices/` và chặn tuyệt đối Path Traversal (`../`) khi đọc file. |
| | `.../tacvu/TacVuDoiSoatThanhToan.java` | Worker `@Scheduled(fixedDelay = 30000)`: quét tối đa 20 bản ghi `RECONCILIATION_REQUIRED` trong `payment_reconciliations`, gọi lại `booking-service` xác nhận (tối đa 10 lần); thành công thì chuyển `RESOLVED` + xuất hóa đơn PDF, quá hạn chuyển `MANUAL_REVIEW_REQUIRED`. |
| **Repository (6 file)** | `KhoGiaoDichThanhToan.java`, `KhoLanThuThanhToan.java`, `KhoHoanTien.java`, `KhoDoiSoatThanhToan.java`, `KhoThongTinVi.java` *(có `@Lock(LockModeType.PESSIMISTIC_WRITE)`)*, `KhoGiaoDichVi.java` | Truy vấn JPA cho 6 bảng trong `payment_db`. |
| **Entity & Enum (8 file)** | `GiaoDichThanhToan.java` *(có `@Version` Optimistic Lock)*, `LanThuThanhToan.java`, `HoanTien.java`, `DoiSoatThanhToan.java`, `ThongTinVi.java`, `GiaoDichVi.java`, `TrangThaiThanhToan.java`, `LoaiGiaoDichVi.java` | Ánh xạ 6 bảng dữ liệu và Enum trạng thái thanh toán / loại giao dịch ví. |
| **DTO, Exception, Migration & Test** | `.../dulieu/*.java` (10 DTO), `.../ngoaile/*`, `db/migration/V1` → `V6` (6 script Flyway), và 3 bộ test: `KiemThuThanhToan.java`, `KiemThuKhoDuLieuThanhToanTest.java`, `KiemThuViVaHoaDonPdfTest.java` | Kiểm thử thanh toán, khóa ví, hoàn tiền, xuất hóa đơn PDF và chống Path Traversal. |

### 6.3. Cơ sở dữ liệu (`payment_db`) & Chi tiết Khóa ngoại (FK)
- **Schema:** `payment_db` — **6 bảng** (Flyway `V1` → `V6`):
  1. `payment_transactions`: `id` (PK), `booking_id` (`UNIQUE`), `customer_id`, `amount`, `currency`, `method`, `status`, `transaction_code` (`UNIQUE`), `callback_status`, `attempt_count`, `current_attempt_reference`, `version` (Optimistic Locking `@Version`), `invoice_code` (`UNIQUE`), `invoice_file_path`, `invoice_generated_at`, timestamps.
  2. `payment_attempts`: lưu từng lần thử thanh toán (`UNIQUE(payment_id, attempt_no)`, `UNIQUE(attempt_reference)`).
  3. `payment_reconciliations`: lưu các giao dịch bị lỗi mạng khi gọi callback sang `booking-service` (`status`, `retry_count`, `next_retry_at`, `last_error`, `resolved_at`).
  4. `refunds`: lịch sử hoàn tiền (`payment_id`, `booking_id`, `amount`, `reason`, `created_at`).
  5. `wallets`: thông tin Ví SportPay (`user_id` `UNIQUE`, `balance`, `status`) — **mỗi người dùng chỉ có đúng 1 ví**.
  6. `wallet_transactions`: sổ cái biến động ví (`wallet_id`, `user_id`, `type`: `TOP_UP`/`PAYMENT`/`REFUND`/`WITHDRAW`/`BONUS_REVERSAL`, `amount`, `balance_before`, `balance_after`, `reference_id`).

- **Khóa ngoại (FK) NỘI BỘ:** Không khai báo `FOREIGN KEY` vật lý trong SQL; toàn vẹn nội bộ được bảo vệ bằng giao dịch ACID `@Transactional`, khóa bi quan `PESSIMISTIC_WRITE` trên `wallets`, khóa lạc quan `@Version` trên `payment_transactions`, cùng các `UNIQUE KEY` (`booking_id`, `user_id`, `invoice_code`, `transaction_code`).
- **Liên kết CHÉO SERVICE (KHÔNG FK vật lý):**
  - `payment_transactions.booking_id`, `refunds.booking_id` → tham chiếu logic `booking_db.bookings(id)`.
  - `payment_transactions.customer_id`, `wallets.user_id`, `wallet_transactions.user_id` → tham chiếu logic `user_db.users(id)`.

### 6.4. Mối quan hệ giao tiếp với các Service khác
- **Gọi đi (Outbound):**
  1. **→ `booking-service` (REST đồng bộ):** gọi `GET /internal/v1/bookings/{id}/payable-summary` (lấy số tiền gốc từ server, không tin giá Client gửi lên) và `POST /internal/v1/bookings/{id}/payment-confirmation` (chốt đơn sang `CONFIRMED`).
  2. **→ `RabbitMQ` → `notification-service` (Bất đồng bộ + Fallback REST):** báo thanh toán thành công, nạp/rút ví, hoàn tiền thành công.
- **Được gọi vào (Inbound):**
  1. **`api-gateway`:** 3 nhóm route (`/payments/**`, `/admin/payments/**`, `/admin/statistics/revenue/**`).
  2. **`booking-service` (REST đồng bộ):** gọi `POST /internal/v1/payments/booking/{id}/reject-pending` (khi đơn hết hạn 10p) và `POST /internal/v1/payments/booking/{id}/refund` (khi khách hủy đơn).

### 6.5. Lời thoại thuyết trình mẫu (Người 4)
> *"Em chào thầy cô và các bạn, em là Trần Văn Bảo, phụ trách **payment-service** ở cổng 8084 — quản lý toàn bộ dòng tiền của ESportKing.*
> *Service của em hỗ trợ 3 kênh thanh toán gồm VietQR Techcombank chuẩn EMVCo (trong package `vietqr/`), thẻ Visa mô phỏng và Ví điện tử nội bộ SportPay, kèm module `hoadon/` tự động xuất Hóa đơn PDF tiếng Việt.*
> *Một quyết định thiết kế quan trọng của nhóm là **gộp Ví SportPay vào trong `payment-service` và `payment_db`** gồm 6 bảng thay vì tách thành dịch vụ riêng. Nhờ đó, thao tác trừ tiền ví, hoàn tiền và ghi sổ cái `balance_before`/`balance_after` chạy trong cùng một giao dịch ACID cục bộ. Em áp dụng khóa bi quan `PESSIMISTIC_WRITE` trên bảng `wallets` để các giao dịch chạy tuần tự, tuyệt đối không xảy ra âm số dư, và dùng `@Version` chống ghi đè trên `payment_transactions`.*
> *Khi thanh toán ví, để tránh giữ kết nối DB lâu khi chờ mạng, `DichVuThanhToan` chỉ gọi REST sang `booking-service` sau khi giao dịch ví đã xong: nếu đơn vừa hết hạn 10 phút thì tự động bù trừ hoàn tiền lại ví; còn nếu đứt mạng thì ghi vào bảng `payment_reconciliations` để tác vụ nền `TacVuDoiSoatThanhToan` chạy mỗi 30 giây tự đối soát lại.*
> *Cuối cùng, khi xong dòng tiền, `payment-service` đẩy sự kiện thông báo qua RabbitMQ. Em xin mời bạn **Nguyễn Trần Tuấn Anh** trình bày dịch vụ cuối cùng là **notification-service**."*

### 6.6. Câu hỏi Q&A hay gặp cho Người 4
- **Hỏi:** *Làm sao đảm bảo khách không sửa số tiền cần trả từ trình duyệt (F12)?*  
  **Đáp:** `payment-service` không tin số tiền từ Frontend. Khi khởi tạo thanh toán, `DichVuThanhToan` luôn gọi nội bộ sang `booking-service` (`/payable-summary`) để lấy đúng `totalAmount` và `customerId` từ server.
- **Hỏi:** *Nếu khách gửi 2 request thanh toán ví cùng lúc trong 1 mili-giây thì sao?*  
  **Đáp:** `KhoThongTinVi` khóa dòng ví bằng `SELECT ... FOR UPDATE` (`PESSIMISTIC_WRITE`), nên request thứ 2 buộc phải chờ request 1 xong, kiểm tra lại số dư mới nhất và không bao giờ bị trừ âm ví.

---

## 7. NGƯỜI 5 — `notification-service` (:8085) — Thông báo Bất đồng bộ RabbitMQ & Email HTML

> **Người trình bày:** Nguyễn Trần Tuấn Anh *(MSV: 2355010012)* | **Thời lượng gợi ý:** 1.5 phút

### 7.1. Vai trò & Nhiệm vụ
`notification-service` là dịch vụ **nhận sự kiện bất đồng bộ (Event-Driven Consumer)** giúp tách rời hoàn toàn việc lưu thông báo in-app và gửi email HTML ra khỏi luồng đặt sân/thanh toán chính, đảm bảo tốc độ phản hồi nhanh và khả năng chịu lỗi cao:
1. **Tiêu thụ sự kiện từ RabbitMQ + Dead Letter Queue (DLQ):** lắng nghe mọi sự kiện đặt sân, thanh toán, hủy hoàn tiền, biến động ví, gọi đồ uống tại sân qua Topic Exchange. Nếu xử lý lỗi không cứu được, tin nhắn được đẩy sang DLQ để không mất dữ liệu.
2. **Chống trùng lặp thông báo (Idempotency):** dựa trên `event_id` kết hợp `UNIQUE INDEX uk_notifications_event_id` — đảm bảo dù RabbitMQ gửi lại tin nhắn hay Fallback REST kích hoạt, người dùng chỉ nhận đúng 1 thông báo.
3. **Dự phòng chịu lỗi (Fallback REST):** cung cấp cổng nội bộ `POST /internal/v1/notifications` để khi RabbitMQ gặp sự cố, `booking-service` và `payment-service` vẫn đẩy được thông báo trực tiếp.
4. **Gửi Email HTML an toàn sau khi Commit DB:** dùng `TransactionSynchronizationManager.afterCommit()` gọi bất đồng bộ `DichVuGuiEmail` (gọi sang `user-service` lấy email người nhận và tự `escapeHtml()` chống XSS trong nội dung thư).
5. **Cung cấp hộp thư In-App cho Frontend:** phân trang thông báo, đếm số chưa đọc, đánh dấu đã đọc từng mục hoặc toàn bộ (`PATCH /read-all`).

### 7.2. Chi tiết từng file mã nguồn (Ở đâu & Tác dụng gì)

| Nhóm | Đường dẫn file (`notification-service/src/main/...`) | Tác dụng cụ thể |
| :--- | :--- | :--- |
| **Khởi chạy & Cấu hình** | `.../notificationservice/UngDungThongBao.java` | Class khởi chạy Spring Boot trên cổng `8085` (bật `@EnableAsync` cho gửi email nền). |
| | `.../cauhinh/BoLocXacThucGateway.java` | Kiểm tra `X-Gateway-Token` cho API người dùng và `X-Internal-Api-Key` cho API Fallback nội bộ `/internal/v1/notifications`. |
| | `.../cauhinh/CauHinhRabbitMq.java` | Khai báo toàn bộ hạ tầng AMQP: TopicExchange `sportbooking.notification.exchange`, Queue bền vững `sportbooking.notification.queue` (routing pattern `notification.#`), **Dead Letter Exchange** `sportbooking.notification.dlx` + **Dead Letter Queue** `sportbooking.notification.dlq` (`notification.dead`) và `Jackson2JsonMessageConverter`. |
| **Controller (API)** | `.../dieukhien/DieuKhienThongBao.java` | REST công khai `/notifications`: `GET /me` (danh sách thông báo phân trang mới nhất), `GET /unread-count` & `GET /me/unread-count` (đếm số chưa đọc cho icon chuông), `PATCH /{id}/read` (đánh dấu đã đọc 1 thông báo, kiểm tra đúng `userId`), `PATCH /read-all` (đánh dấu đã đọc tất cả). |
| | `.../dieukhien/DieuKhienNoiBoThongBao.java` | **Internal REST `POST /internal/v1/notifications`**: cổng dự phòng (Fallback) khi `booking-service` hoặc `payment-service` không kết nối được RabbitMQ. |
| **Service & Consumer** | `.../dichvu/NguoiLangNgheThongBao.java` | **RabbitMQ Consumer** gắn `@RabbitListener(queues = "sportbooking.notification.queue")`, nhận JSON payload `YeuCauTaoThongBao` và chuyển vào `DichVuThongBao.taoThongBao(...)`. |
| | `.../dichvu/DichVuThongBao.java` | Xử lý lưu thông báo: (1) kiểm tra trùng `existsByEventId(eventId)` + bắt `DataIntegrityViolationException` chống race condition; (2) lưu bản ghi vào `notifications`; (3) đăng ký hook **`afterCommit()`** chỉ gọi gửi Email HTML bất đồng bộ sau khi DB đã commit chắc chắn; (4) xử lý truy vấn/đánh dấu đã đọc. |
| | `.../dichvu/DichVuGuiEmail.java` | Chạy `@Async`: gọi `DichVuGoiUserNoiBo` lấy email & họ tên người nhận, dựng mẫu Email HTML có `escapeHtml()` chống XSS và gửi qua Gmail SMTP (`JavaMailSender`). |
| | `.../dichvu/DichVuGoiUserNoiBo.java` | Client REST nội bộ gọi `GET /internal/v1/users/{id}/contact` (kèm `X-Internal-Api-Key`) sang `user-service` để lấy email người dùng. |
| **Repository, Entity, DTO & Exception** | `.../khodulieu/KhoThongBao.java`, `.../thucthe/ThongBao.java`, `.../dulieu/TraVeThongBao.java`, `YeuCauTaoThongBao.java`, `.../ngoaile/XuLyLoiHeThong.java` | JPA Repository (có `existsByEventId`, `countByUserIdAndIsReadFalse`, `markAllAsReadByUserId`), Entity ánh xạ bảng `notifications`, DTO và bộ bắt lỗi chuẩn. |
| **Flyway & Test** | `.../db/migration/V1__init_notification_schema.sql`, `V2__add_notification_event_id.sql` + `src/test/.../KiemThuThongBaoTest.java` | Tạo bảng `notifications`, bổ sung cột & khóa duy nhất `event_id`, và Unit Test kiểm chứng chống trùng lặp thông báo. |

### 7.3. Cơ sở dữ liệu (`notification_db`) & Chi tiết Khóa ngoại (FK)
- **Schema:** `notification_db` — **1 bảng duy nhất** (Flyway `V1` → `V2`):
  - `notifications`: `id` (PK), `user_id`, `event_id` (`UNIQUE INDEX uk_notifications_event_id`), `title`, `message` (TEXT), `type`, `is_read` (DEFAULT FALSE), `created_at`. Index `idx_notifications_user (user_id, created_at DESC)` giúp truy vấn hộp thư theo thời gian cực nhanh.
- **Khóa ngoại (FK) NỘI BỘ:** Không có vì schema chỉ có 1 bảng độc lập, tối ưu cho tốc độ ghi cao (high-throughput).
- **Liên kết CHÉO SERVICE (KHÔNG FK vật lý):**
  - `notifications.user_id` → tham chiếu logic tới `user_db.users(id)`. Khi cần địa chỉ email để gửi thư, `notification-service` không truy cập `user_db` mà gọi REST nội bộ `GET /internal/v1/users/{id}/contact` sang `user-service`.

### 7.4. Mối quan hệ giao tiếp với các Service khác
- **Nhận sự kiện từ đâu (Inbound)?**
  1. **Từ `booking-service` & `payment-service` qua RabbitMQ (kênh chính):** 2 service kia publish message vào `sportbooking.notification.exchange` → định tuyến vào `sportbooking.notification.queue` → `NguoiLangNgheThongBao` tiêu thụ.
  2. **Từ `booking-service` & `payment-service` qua Internal REST (kênh dự phòng):** khi RabbitMQ tắt hoặc nghẽn, 2 service gọi thẳng `POST /internal/v1/notifications`.
  3. **Từ `api-gateway`:** chuyển tiếp `/api/v1/notifications/**` cho Frontend lấy danh sách & đếm chưa đọc.
- **Gọi đi đâu (Outbound)?**
  1. **→ `user-service` (Internal REST):** `GET /internal/v1/users/{id}/contact` để lấy email & tên người nhận.
  2. **→ Gmail SMTP (Bên ngoài):** gửi email xác nhận HTML bất đồng bộ.

### 7.5. Lời thoại thuyết trình mẫu (Người 5)
> *"Em chào thầy cô và các bạn, em là Nguyễn Trần Tuấn Anh, phụ trách **notification-service** ở cổng 8085.*
> *Mục tiêu của `notification-service` là tách toàn bộ việc lưu thông báo và gửi email sang xử lý bất đồng bộ, để các luồng đặt sân hay thanh toán không bao giờ bị chậm hay chết dây chuyền khi gửi mail.*
> *Trong mã nguồn, em cấu hình RabbitMQ ở `CauHinhRabbitMq.java` gồm Topic Exchange `sportbooking.notification.exchange`, hàng đợi chính `sportbooking.notification.queue` và một **Dead Letter Queue** (`sportbooking.notification.dlq`) để giữ lại tin nhắn lỗi không bị thất lạc. Lớp `NguoiLangNgheThongBao` lắng nghe hàng đợi này và đẩy vào `DichVuThongBao`.*
> *Về cơ sở dữ liệu `notification_db`, em thiết kế gọn gồm 1 bảng `notifications` không có khóa ngoại chéo sang `user_db`. Điểm quan trọng nhất ở bảng này là cột `event_id` có `UNIQUE INDEX uk_notifications_event_id` — giúp chống lưu lặp thông báo nếu RabbitMQ gửi lại tin nhắn hoặc khi chuyển sang kênh dự phòng Fallback REST `POST /internal/v1/notifications` lúc broker gặp sự cố.*
> *Sau khi lưu DB commit thành công nhờ hook `afterCommit()`, `DichVuGuiEmail` mới gọi bất đồng bộ sang `user-service` lấy email qua `/internal/v1/users/{id}/contact`, lọc chống XSS bằng `escapeHtml()` rồi gửi mail HTML cho khách.*
> *Đó là toàn bộ phần trình bày chi tiết 6 service của Nhóm 7. Em xin nhường lại cho nhóm trưởng tổng kết và tiến hành demo trực tiếp ạ!"*

### 7.6. Câu hỏi Q&A hay gặp cho Người 5
- **Hỏi:** *Tại sao phải đợi `afterCommit()` mới gửi email?*  
  **Đáp:** Vì nếu DB gặp lỗi và rollback transaction sau khi đã lỡ gửi email, khách sẽ nhận được email xác nhận một thông báo không tồn tại trong hệ thống. Đăng ký `TransactionSynchronization.afterCommit()` đảm bảo chỉ gửi email khi bản ghi thông báo đã lưu chắc chắn trong MySQL.
- **Hỏi:** *Nếu container RabbitMQ bị tắt đột ngột thì thông báo có mất không?*  
  **Đáp:** Không ạ. Bên gửi (`booking-service` và `payment-service`) đã cài cơ chế try-catch: ngay khi gửi RabbitMQ lỗi sẽ tự động Fallback gọi sang API nội bộ `POST /internal/v1/notifications` của `notification-service`. Nhờ chung cơ chế kiểm tra `event_id`, cả 2 đường đều đảm bảo không bị trùng thông báo.

---

## 8. Kịch Bản 7 Bước Demo Trực Tiếp Trước Hội Đồng

> **Chuẩn bị trước giờ demo:** Chạy `.\reset_demo_data.bat` (khi backend đang tắt) để đưa dữ liệu về sạch từ đơn `#1`. Nếu muốn demo nạp/rút tiền ảo & tự xác nhận thanh toán mô phỏng trực tiếp trên Ví SportPay/VietQR, bật `PAYMENT_DEMO_MODE=true` trong `.env` trước khi chạy `.\run_all.bat`.

### Bước 1: Khởi Động & Giới Thiệu Cổng Gateway (1 phút)
* Khởi chạy hệ thống bằng `.\run_all.bat` (hoặc `docker compose up -d`) và mở `http://localhost:5173`.
* Nhấn mạnh: Mọi request từ trình duyệt đều đi qua **API Gateway (`:8080`)** để giải mã JWT HttpOnly Cookie, kiểm tra Redis `tokenVersion`, xác thực CSRF và định tuyến tới 5 microservices backend.

### Bước 2: Đăng Nhập & Khám Phá 3 Cơ Sở — 30 Sân Hà Nội (1 phút)
* Dùng nút **1-Click Login** hoặc đăng nhập tài khoản khách hàng **`customer` / `customer123`** (quản lý tại `tai-khoan-mac-dinh.json`).
* Mở trang **"Tìm Sân"**: trình diễn 3 cơ sở (Cầu Giấy, Đống Đa, Hà Đông) và 30 sân thuộc 4 bộ môn (Bóng đá, Cầu lông, Bóng rổ, Tennis).

### Bước 3: Lưới Khung Giờ 30 Phút & Báo Giá Real-Time (1.5 phút)
* Chọn 1 sân (VD: Sân Cầu Lông tại Cơ sở Cầu Giấy), chọn ngày & khung giờ trên lưới 30 phút (`06:00–22:30`) — chỉ ra các khung giờ quá khứ/đã kín bị tự động vô hiệu hóa.
* Hệ thống gọi `POST /api/v1/bookings/preview` tách rõ giá gốc, phụ phí giờ vàng và **tự động chọn Voucher lợi nhất (`⭐ Tốt nhất`)** trong kho mã ưu đãi (`CHAOBANMOI`, `THETHAO50`...).

### Bước 4: Đặt Giữ Chỗ 10 Phút, Thanh Toán & Xuất Hóa Đơn PDF (2 phút)
* Bấm **"Đặt giữ chỗ ngay"** → tạo đơn `PENDING_PAYMENT`, khóa slot trên `active_slot_locks` với bộ đếm ngược 10 phút.
* Mở màn Thanh toán, giới thiệu 3 kênh (VietQR Techcombank EMVCo, Visa demo, Ví SportPay): nạp tiền demo vào Ví (khi bật `PAYMENT_DEMO_MODE=true`) và bấm **Thanh toán bằng Ví (1-Chạm)**.
* Chuông *"Ting! 🔔"* vang lên, đơn sang `CONFIRMED`, sinh **mã QR Check-in HMAC-SHA256** và **tải Hóa đơn PDF tiếng Việt**.

### Bước 5: Trạm Check-in Trực Ban, Gọi Phục Vụ Tại Sân & Trả Sân (1.5 phút)
* Mở tab ẩn danh đăng nhập nhân viên **`staff1` / `staff123`** (Cơ Sở 1 — Cầu Giấy) → vào cổng `/checkin`.
* Quét mã QR vé của khách: xác thực đúng chữ ký & đúng cơ sở → chuyển `CHECKED_IN` (**vẫn giữ nguyên khóa slot** trong suốt ca thi đấu); thử quét vé cơ sở khác để chứng minh cảnh báo *"Khách hàng đi nhầm cơ sở!"*.
* Từ tab khách hàng, mở Widget linh vật mèo gửi nhanh 1 câu hỏi cho **Trợ lý AI** và bấm **Gọi phục vụ tại sân** (nước uống/dụng cụ) → sang tab Staff thấy thông báo đến ngay ở tab **Yêu Cầu Phục Vụ**.
* Nhân viên bấm **"Xác nhận trả sân"** → đơn sang `COMPLETED` và giải phóng khóa slot.

### Bước 6: Kiểm Chứng Chính Sách Hủy Đơn & Hoàn Tiền Tự Động (1.5 phút)
* Quay lại tài khoản `customer`, đặt và thanh toán 1 đơn mới.
* Vào **"Đặt Sân Của Tôi"** → bấm **"Hủy & Hoàn Tiền"**:
  * **Popup `ModalHuyHoanTien`** hiển thị đếm ngược thời gian thực và highlight đúng mức hoàn (**100%** nếu trước ≥ 12h, **80%** nếu 5–12h, **50%** nếu dưới 5h).
  * Xác nhận hủy → mở khóa slot ngay lập tức, tiền hoàn cộng thẳng vào Ví SportPay và xuất hiện thông báo mới trên chuông.

### Bước 7: Quản Lý Ví SportPay (Rút Tiền Demo) & Trang Quản Trị Admin (1.5 phút)
* Mở **Modal Ví SportPay** → tab **"Rút tiền về NH"**: bấm *"Quét Demo"*, nhập thử `< 2.000 đ` để chứng minh validation, sau đó rút số tiền hợp lệ + tick xác nhận → số dư giảm ngay, ghi vết sổ cái `balance_before`/`balance_after`.
* *(Tùy thời gian)* Chuyển sang **`admin` / `admin123`** tại `/admin` để cho hội đồng xem nhanh biểu đồ doanh thu thực nhận, quản lý 30 sân và tính năng khóa tài khoản thu hồi phiên tức thì qua Redis.

---

## 9. Bộ Câu Hỏi Phản Biện Chung Của Hội Đồng

*(Bổ sung cho các câu hỏi Q&A riêng của từng thành viên ở mục 4.7, 5.6, 6.6 và 7.6)*

1. **Hỏi: Tại sao không tách Ví điện tử thành `wallet-service` riêng?**  
   **Đáp:** Để đảm bảo tính nguyên tử **ACID** trong cùng schema `payment_db` giữa giao dịch thanh toán (`payment_transactions`), hoàn tiền (`refunds`) và số dư ví (`wallets`), tránh bẫy Distributed Monolith và rollback 2PC phức tạp khi mạng lỗi.
2. **Hỏi: Nếu 2 người bấm đặt cùng 1 sân, cùng 1 khung giờ tại cùng 1 mili-giây thì sao?**  
   **Đáp:** Bảng `active_slot_locks` đặt ràng buộc `UNIQUE(court_id, booking_date, slot_start)` ở mức MySQL. Chỉ đúng 1 transaction insert thành công, người thứ 2 lập tức nhận `409 SLOT_UNAVAILABLE` (đã có test đa luồng trong `KiemThuChongDatTrung.java`).
3. **Hỏi: JWT là stateless thì làm sao Admin khóa tài khoản là người dùng bị đăng xuất ngay?**  
   **Đáp:** Nhúng `tokenVersion` vào JWT và đồng bộ cache trên **Redis 7** (`user:token_version:{id}`). Khi Admin khóa tài khoản, `user-service` đánh dấu `-1` trên Redis → `api-gateway` từ chối ngay (`401`) ở request kế tiếp dù JWT chưa hết hạn.
4. **Hỏi: Khách chụp ảnh QR giả hoặc sửa mã Token để check-in sân người khác thì sao?**  
   **Đáp:** Token QR được ký **HMAC-SHA256** (`CheckinSecurityUtil`) gắn `bookingId`, `customerId`, thời hạn và so sánh hằng thời gian (`MessageDigest.isEqual`). Sửa bất kỳ ký tự nào sẽ bị từ chối sai chữ ký, đồng thời nhân viên trực cơ sở nào chỉ quét được vé đúng cơ sở đó.
