# ESportKing — Hệ Thống Đặt Sân Thể Thao Thông Minh (Microservices)

> **Đồ án môn học:** Phát triển Phần mềm Hướng Dịch vụ (SOA & Microservices)  
> **Trường / Khoa:** Trường Đại học Kiến trúc Hà Nội — Khoa Công nghệ Thông tin  
> **Lớp / Nhóm:** 23CN1 — Nhóm 7 | **GVHD:** ThS. TS. Nguyễn Hồng Thanh  
> **Kiến trúc:** 1 API Gateway + 5 Business Microservices | Database-per-Service (5 Schema MySQL 8.0, 26 bảng) | Redis 7 | RabbitMQ 3.13 (+ DLQ) | React 18 + Vite | Docker Compose (10 containers)

---

## Hệ Thống 3 Tài Liệu Chuẩn Của Đồ Án

Toàn bộ tài liệu dự án được tinh gọn thành **3 file Markdown** phân trách nhiệm rõ ràng, không trùng lặp:

| Tài liệu | Nội dung chính |
|---|---|
| **[README.md](README.md)** *(Tài liệu này)* | Bao quát toàn bộ hệ thống: kiến trúc 6 microservices, **hướng dẫn cài đặt & chạy chương trình (Windows, Docker, Online Tunnel, Reset demo)**, tài khoản mẫu, đặc tả chi tiết các luồng nghiệp vụ, bảo mật đa tầng, tiến độ & tiêu chuẩn nghiệm thu. |
| **[CAU_TRUC_CHUONG_TRINH_VA_PHAN_CONG_NHOM.md](CAU_TRUC_CHUONG_TRINH_VA_PHAN_CONG_NHOM.md)** | Cấu trúc thư mục toàn dự án, quy ước phân tầng package, bảng phân công 5 thành viên Nhóm 7, cấu trúc mã nguồn & 5 schema CSDL (26 bảng), quy trình ghép nối code. |
| **[KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md](KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md)** | Kịch bản thuyết trình chi tiết từng thành viên (file mã nguồn, bảng/FK, quan hệ gọi liên dịch vụ, lời thoại mẫu, Q&A riêng), kịch bản **Demo 7 bước** trước hội đồng và bộ câu hỏi phản biện chung. |

---

## MỤC LỤC

1. [Tổng Quan Kiến Trúc & Danh Mục Dịch Vụ](#1-tổng-quan-kiến-trúc--danh-mục-dịch-vụ)
2. [Hướng Dẫn Cài Đặt & Chạy Toàn Bộ Chương Trình](#2-hướng-dẫn-cài-đặt--chạy-toàn-bộ-chương-trình)
3. [Tài Khoản Thử Nghiệm & Phân Quyền RBAC](#3-tài-khoản-thử-nghiệm--phân-quyền-rbac)
4. [Đặc Tả Chi Tiết Các Luồng Nghiệp Vụ & Tác Vụ Chạy Nền](#4-đặc-tả-chi-tiết-các-luồng-nghiệp-vụ--tác-vụ-chạy-nền)
5. [Kiến Trúc Bảo Mật Đa Tầng & Phòng Chống Tấn Công](#5-kiến-trúc-bảo-mật-đa-tầng--phòng-chống-tấn-công)
6. [Tiến Độ 5 Giai Đoạn, Tối Ưu Hóa & Tiêu Chuẩn Nghiệm Thu SOA](#6-tiến-độ-5-giai-đoạn-tối-ưu-hóa--tiêu-chuẩn-nghiệm-thu-soa)

---

## 1. Tổng Quan Kiến Trúc & Danh Mục Dịch Vụ

Hệ thống áp dụng mô hình **Database-per-Service**: mỗi microservice nghiệp vụ quản lý độc lập 1 schema MySQL riêng, không `JOIN` hoặc tạo `FOREIGN KEY` chéo database.

```mermaid
flowchart TD
    UserClient["Web Frontend (React 18 + Vite :5173)"] -->|HTTP / REST| Gateway["1. API Gateway (:8080)<br/>JWT, CSRF, Rate Limit, Route"]
    Gateway <-->|tokenVersion| Redis[("Redis 7 (:6379)")]
    Gateway --> US["2. User Service (:8081)<br/>user_db (2 bảng)"]
    Gateway --> CS["3. Court Service (:8082)<br/>court_db (8 bảng)"]
    Gateway --> BS["4. Booking Service (:8083)<br/>booking_db (9 bảng)"]
    Gateway --> PS["5. Payment Service (:8084)<br/>payment_db (6 bảng)"]
    Gateway --> NS["6. Notification Service (:8085)<br/>notification_db (1 bảng)"]

    US -.->|Sync tokenVersion| Redis
    BS -->|REST nội bộ| CS
    BS <-->|REST 2 chiều| PS
    BS -->|AMQP / Fallback REST| MQ[("RabbitMQ 3.13 (:5672)<br/>+ DLQ")]
    PS -->|AMQP / Fallback REST| MQ
    MQ -->|Consumer| NS
    NS -.->|Lấy email| US
```

### Bảng Phân Bổ Cổng (Ports) & Schemas

| Dịch Vụ | Module | Cổng | Schema / Hạ tầng | Chức Năng Cốt Lõi |
|---|---|---:|---|---|
| **API Gateway** | `api-gateway` | `8080` | Redis Cache | Single Entrypoint, định tuyến `/api/v1/**`, chặn `/internal/**`, tước header giả mạo, Rate Limit (Auth/AI), Double-Submit CSRF, giải mã JWT Cookie & kiểm tra thu hồi phiên qua Redis. |
| **User Service** | `user-service` | `8081` | `user_db` | Đăng ký/Đăng nhập, BCrypt, OTP Email `@Async`, JWT HttpOnly, RBAC, tự nạp tài khoản mẫu từ `tai-khoan-mac-dinh.json`, đồng bộ `tokenVersion` lên Redis. |
| **Court Service** | `court-service` | `8082` | `court_db` | Quản lý 3 cơ sở Hà Nội, 4 môn thể thao (Bóng đá, Cầu lông, Bóng rổ, Tennis), 30 sân thi đấu, giờ hoạt động `06:00–22:30`, bảng giá giờ vàng & tiện ích. |
| **Booking Service** | `booking-service` | `8083` | `booking_db` | Lưới slot 30 phút, khóa slot tạm 10 phút chống đặt trùng, báo giá real-time, 12 Voucher (8 công khai + 4 đổi điểm), sân yêu thích, QR Check-in HMAC, Trợ lý AI (Gemini) & Phục vụ tại sân. |
| **Payment Service** | `payment-service` | `8084` | `payment_db` | Thanh toán 3 kênh (VietQR Techcombank EMVCo, Visa demo, Ví SportPay `PESSIMISTIC_WRITE`), hoàn tiền tự động vào ví, đối soát tự động (`payment_reconciliations`), xuất Hóa đơn PDF tiếng Việt. |
| **Notification Service** | `notification-service` | `8085` | `notification_db` | Consumer RabbitMQ (+ Dead Letter Queue), chống trùng theo `event_id`, Fallback REST, hộp thư In-App (`read-all`), gửi Email HTML `@Async` sau `afterCommit()`. |
| **Web Frontend** | `frontend` | `5173` | React 18 + Vite | SPA 9 trang tinh gọn, Tailwind CSS, Role Route Guards, Modal Ví SportPay (Portal), Popup Hủy & Hoàn tiền (Framer Motion), Widget AI/Phục vụ tại sân, âm thanh Web Audio API. |
| **Hạ tầng Docker** | `docker-compose.yml` | `3306 / 6379 / 5672` | MySQL 8 / Redis 7 / RabbitMQ 3.13 | Đóng gói đồng bộ **10 container** trong mạng nội bộ `sport-network` (RabbitMQ UI port `15672`). |

### Lý Do Thiết Kế Đúng 6 Microservices
1. **Ranh giới nghiệp vụ rõ ràng (Bounded Context — DDD):** Định danh (`user`), Tài nguyên sân (`court`), Đặt lịch & vận hành (`booking`), Dòng tiền (`payment`), Truyền thông (`notification`) và Cổng biên (`api-gateway`).
2. **Đảm bảo ACID cho dòng tiền, tránh Distributed Monolith:** Giữ Ví SportPay (`wallets`, `wallet_transactions`) trong `payment-service` giúp trừ ví, thanh toán, hoàn tiền và ghi sổ cái nằm trong **1 giao dịch ACID cục bộ** thay vì 2PC phức tạp qua mạng.
3. **Cân bằng tài nguyên triển khai:** 6 instance Spring Boot 3 (Java 21) sử dụng ~3.5 GB RAM, chạy mượt khi demo trực tiếp trên máy cá nhân lẫn Docker Compose.

---

## 2. Hướng Dẫn Cài Đặt & Chạy Toàn Bộ Chương Trình

### 2.1. Yêu Cầu Môi Trường
* **Java (JDK):** Phiên bản **21** (Oracle JDK 21 hoặc Eclipse Temurin 21).
* **Node.js & npm:** Phiên bản **18.x** hoặc **20.x**.
* **MySQL:** **MySQL 8.0** chạy tại `localhost:3306` (nếu chạy local không dùng Docker).
* **Maven:** Đã tích hợp sẵn Maven Wrapper (`mvnw.cmd`), không cần cài Maven toàn cục.
* **Docker Desktop:** *(Tùy chọn)* Khi muốn chạy trọn bộ 10 container bằng Docker Compose.

### 2.2. Cấu Hình Biến Môi Trường (`.env`)
Sao chép `.env.example` thành `.env` tại thư mục gốc và điều chỉnh khi cần:
* **CSDL:** `MYSQL_HOST`, `MYSQL_PORT=3306`, `MYSQL_ROOT_PASSWORD`, `MYSQL_USER=sport_user`, `MYSQL_PASSWORD`.
* **Bảo mật:** `JWT_SECRET` (tối thiểu 256-bit), `INTERNAL_API_KEY`, `GATEWAY_TOKEN`.
* **Chế độ thanh toán demo:** `PAYMENT_DEMO_MODE=false` *(mặc định khóa tiền ảo; đặt `true` khi cần demo nạp/rút ví & xác nhận thanh toán mô phỏng)*, `PAYMENT_MAX_DEMO_TOPUP=5000000`, `INVOICE_STORAGE_DIR=./invoices`.
* **Trợ lý AI (tùy chọn):** `GEMINI_API_KEY` *(để trống hệ thống vẫn chạy Smart FAQ nội bộ bình thường)*.
* **Email SMTP (tùy chọn):** `SMTP_HOST=smtp.gmail.com`, `SMTP_PORT=587`, `SMTP_USER`, `SMTP_PASS` *(nếu để trống, mã OTP sẽ in ra log `logs/user-service.log`)*.

### 2.3. Cách 1 — Chạy Local 1-Click Trên Windows (`run_all.bat`)

#### Bước 1: Tạo sẵn 5 Schema MySQL
Khởi động MySQL Server tại cổng `3306` (hoặc chạy `docker compose up -d mysql redis rabbitmq`), sau đó chạy `docker/mysql/init.sql` hoặc đoạn SQL sau:
```sql
CREATE DATABASE IF NOT EXISTS user_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS court_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS booking_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS payment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
*(Flyway Migration trong từng service sẽ tự động tạo đủ 26 bảng và nạp dữ liệu 3 cơ sở, 30 sân, 12 voucher khi khởi động).*

#### Bước 2: Khởi Chạy Hệ Thống
Mở PowerShell / Command Prompt tại thư mục gốc dự án và chạy:
```powershell
.\run_all.bat
```
Script `run_all.bat` tự động thực hiện toàn bộ quy trình:
1. Nạp biến môi trường từ `.env` (nếu có).
2. Kiểm tra Java, Node/npm, cổng MySQL (`3306`) và đảm bảo các cổng `8080–8085` đang trống.
3. Biên dịch đồng bộ JAR mới nhất (`.\mvnw.cmd package -DskipTests`) và cài `frontend\node_modules` nếu thiếu.
4. Khởi động ngầm 6 backend microservices (`8081` → `8085` → `8080`), ghi log riêng vào thư mục `logs\*.log`.
5. Chờ `api-gateway` sẵn sàng trên cổng `8080`, sau đó chạy Vite Frontend và tự mở **`http://localhost:5173`**.

#### Bước 3: Dừng Hệ Thống Local
* **Dừng Frontend:** Nhấn `Ctrl + C` tại cửa sổ đang chạy `run_all.bat`.
* **Dừng 6 Backend Services:** Chạy lệnh sau trong PowerShell để giải phóng cổng `8080–8085`:
```powershell
Stop-Process -Name java -Force
```

### 2.4. Cách 2 — Chạy Trọn Bộ 10 Container Bằng Docker Compose
```powershell
# 1. Build và khởi động toàn bộ 10 container (MySQL, Redis, RabbitMQ, 6 services, Frontend Nginx)
docker compose up --build -d

# 2. Theo dõi log toàn hệ thống
docker compose logs -f

# 3. Dừng và giải phóng container (thêm -v nếu muốn xóa cả volume DB)
docker compose down
```
Các địa chỉ truy cập sau khi khởi động:
* **Web Frontend:** `http://localhost:5173`
* **API Gateway:** `http://localhost:8080/api/v1`
* **Swagger / OpenAPI:** `/swagger-ui.html` trên từng service backend
* **RabbitMQ Management UI:** `http://localhost:15672` (`guest` / `guest`)
* **Redis:** `localhost:6379` | **MySQL:** `localhost:3306` (`sport_user` / `123456`)

### 2.5. Cách 3 — Chia Sẻ Demo Online Qua Cloudflare Tunnel (`share_online.bat`)
Khi hệ thống backend đang chạy, để mở link HTTPS công khai (`https://*.trycloudflare.com`) cho giảng viên/nhóm truy cập từ điện thoại hoặc máy khác:
```powershell
.\share_online.bat
```
Script tự động build `frontend/dist` nếu chưa có, khởi chạy web server tại `http://127.0.0.1:4173` (`scripts/serve-web.mjs` — proxy `/api/v1` cùng tên miền) và mở Cloudflare Quick Tunnel. Nhấn `Ctrl + C` để đóng link.

### 2.6. Làm Sạch Dữ Liệu Demo & Kiểm Tra Biên Dịch
* **Dừng nhanh 6 Backend (`8080–8085`) và Reset sạch dữ liệu trước khi demo** *(mở Terminal PowerShell tại thư mục gốc dự án)*:
  ```powershell
  Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object { $_.LocalPort -in 8080..8085 } | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
  .\reset_demo_data.bat
  ```
  *(Tùy chọn — xóa luôn các file hóa đơn PDF cũ trong `invoices/` nếu muốn làm sạch hoàn toàn):*
  ```powershell
  Remove-Item -Path .\invoices\*.pdf -Force -ErrorAction SilentlyContinue
  ```
  Script `reset_demo_data.bat` sẽ xóa toàn bộ đơn đặt, khóa slot, yêu cầu phục vụ, giao dịch thanh toán, ví, thông báo, OTP và các tài khoản khách hàng phát sinh; giữ nguyên 4 tài khoản lõi (`admin`, `staff1`, `staff2`, `staff3`) cùng danh mục 3 cơ sở, 30 sân và 12 voucher. Sau khi reset xong, chạy lại `.\run_all.bat` (và `.\share_online.bat` nếu cần link public).
* **Kiểm tra biên dịch & kiểm thử nhanh:**
  ```powershell
  .\mvnw.cmd test-compile
  npm run build --prefix frontend
  ```

---

## 3. Tài Khoản Thử Nghiệm & Phân Quyền RBAC

Toàn bộ tài khoản mặc định được quản lý tập trung tại **[`tai-khoan-mac-dinh.json`](tai-khoan-mac-dinh.json)** ở thư mục gốc. Khi chỉnh sửa file này, cả nút **1-Click Login** trên Frontend lẫn `user-service` (khi khởi động lại) sẽ tự đồng bộ mà không cần sửa code.

Hệ thống chuẩn hóa **3 vai trò trên giao diện** (`CUSTOMER`, `STAFF`, `ADMIN`; đã gộp `/owner` về `/admin`), kiểm soát chặt ở cả Backend (`X-User-Role` từ Gateway) và Frontend (`Role Route Guards` trong `App.jsx`):

| Vai Trò | Đăng Nhập | Mật Khẩu | Phạm Vi Quyền Hạn |
|---|---|---|---|
| **ADMIN** | `admin` | `admin123` | Quản trị toàn hệ thống tại `/admin`: thống kê doanh thu/đơn đặt thực từ DB, quản lý 30 sân & bảng giá, quản lý tài khoản (khóa/mở khóa thu hồi phiên tức thì, bảo vệ 4 tài khoản lõi), giám sát Check-in cả 3 cơ sở. |
| **STAFF (CS1)** | `staff1` | `staff123` | Nhân viên trực ban **Cơ Sở 1 (Cầu Giấy)**: cổng `/checkin` gồm tab Check-in QR/Trả sân và tab Yêu cầu phục vụ tại sân. **Khóa cứng phạm vi đúng CS1.** |
| **STAFF (CS2)** | `staff2` | `staff123` | Nhân viên trực ban **Cơ Sở 2 (Đống Đa)**. |
| **STAFF (CS3)** | `staff3` | `staff123` | Nhân viên trực ban **Cơ Sở 3 (Hà Đông)**. |
| **CUSTOMER** | *(Tự đăng ký)* | *(Tự tạo + OTP)* | Khách hàng tự đăng ký qua form **Đăng ký** (xác thực OTP email): tìm sân, đặt sân, thanh toán, xem vé QR + tải hóa đơn PDF, hủy & hoàn tiền, gọi phục vụ tại sân khi đã Check-in, đổi điểm voucher, chat Trợ lý AI. |

> **Lưu ý quan trọng về Ví SportPay & Chế độ Demo:**
> * Ví mới luôn khởi tạo với số dư **`0 VNĐ`** (migration `V6__revoke_legacy_wallet_bonus.sql` đã thu hồi khoản tặng 1 triệu cũ và ghi nhận `BONUS_REVERSAL` để đối chiếu, không làm âm số dư).
> * Mặc định `PAYMENT_DEMO_MODE=false`: khóa các API nạp/rút tiền ảo và tự xác nhận thanh toán mô phỏng vì hệ thống chưa tích hợp webhook ngân hàng thật. Chỉ bật `PAYMENT_DEMO_MODE=true` trong `.env` khi chủ động demo bằng tiền giả lập (giới hạn nạp tối đa `5.000.000 VNĐ`/lần).

---

## 4. Đặc Tả Chi Tiết Các Luồng Nghiệp Vụ & Tác Vụ Chạy Nền

### 4.1. Luồng Xác Thực, OTP & Quản Lý Phiên
```mermaid
stateDiagram-v2
    [*] --> DANG_KY: Nhập Form Đăng ký
    DANG_KY --> CHO_XAC_THUC_OTP: Gửi OTP 6 số @Async (Hạn 5 phút)
    CHO_XAC_THUC_OTP --> HOAT_DONG: Xác thực OTP đúng (ACTIVE)
    CHO_XAC_THUC_OTP --> VO_HIEU_OTP: Nhập sai tối đa 5 lần (Hủy OTP cũ)
    HOAT_DONG --> DANG_NHAP: Cấp JWT Cookie HttpOnly + XSRF-TOKEN
    DANG_NHAP --> THU_HOI_PHIEN: Đăng xuất / Admin khóa (Redis tokenVersion = -1)
    THU_HOI_PHIEN --> [*]
```
* OTP dùng `SecureRandom` (6 chữ số, hạn 5 phút), ép cooldown gửi lại và chống spam (`429 TOO_MANY_REQUESTS`), gửi qua Gmail SMTP bằng `@Async` giúp API phản hồi `< 100ms`.

### 4.2. Danh Mục 30 Sân Hà Nội & Lưới Khung Giờ 30 Phút Chống Quá Giờ
* **3 cụm cơ sở tại Hà Nội (10 sân/cơ sở, tổng 30 sân, 4 bộ môn):** Cơ Sở 1 — 18 Duy Tân (Cầu Giấy), Cơ Sở 2 — 102 Trường Chinh (Đống Đa), Cơ Sở 3 — 27 Quang Trung (Hà Đông).
* **Lưới 30 phút (`06:00 – 22:30`):** Kiểm tra 2 lớp FE + BE (`DichVuTinhGiaVaKiemTraSan`): `startSlot` bắt buộc mốc `:00` / `:30`, thời lượng bội số 30p (tối thiểu 60p), đặt trước ≥ 15 phút, chặn vượt nửa đêm (`422`) và chặn ngoài giờ đóng cửa (`409 OUT_OF_OPERATING_HOURS`). Frontend tự làm mờ slot quá khứ/đã đặt và tự chuyển mặc định sang **Ngày mai** nếu hôm nay hết giờ.

### 4.3. Đặt Giữ Chỗ 10 Phút, Báo Giá Real-Time & Kho 12 Voucher
```mermaid
sequenceDiagram
    autonumber
    actor Khach as Khách hàng
    participant GW as API Gateway (:8080)
    participant BS as Booking Service (:8083)
    participant CS as Court Service (:8082)
    participant DB as booking_db

    Khach->>GW: POST /api/v1/bookings/preview
    GW->>BS: Forward (X-User-Id, X-User-Role)
    BS->>CS: GET /internal/v1/courts/{id}/booking-configuration
    CS-->>BS: Giờ mở cửa + giá cơ bản + phụ phí giờ vàng
    BS-->>Khach: Báo giá chi tiết + Voucher tối ưu

    Khach->>GW: POST /api/v1/bookings (kèm Idempotency-Key)
    GW->>BS: Forward
    BS->>DB: INSERT bookings (PENDING_PAYMENT, expired_at = +10p)
    BS->>DB: INSERT active_slot_locks (UNIQUE court_id, booking_date, slot_start)
    Note over DB: Trùng khung giờ -> ném 409 SLOT_UNAVAILABLE
    BS-->>Khach: 201 Created (Hạn thanh toán 10 phút)
```
* **Chống đặt trùng tuyệt đối:** `active_slot_locks` đặt `UNIQUE KEY (court_id, booking_date, slot_start)` ở mức MySQL + bảng `booking_idempotency` (SHA-256) chống bấm đúp tạo 2 đơn.
* **Kho 12 Voucher & Tự động chọn mã tốt nhất:** Đồng bộ **8 mã công khai** (`CHAOBANMOI`, `THELUC2026`, `CUOITUAN`, `CUOITUANXU`, `VIPSPORT`, `PICKLE50`, `TRIAN2026`, `THETHAO50`) và **4 mã đổi điểm thành viên** (hạng Đồng/Bạc/Vàng/Kim Cương lưu tại `user_vouchers`). Trang chi tiết sân tự động tính và áp mã tiết kiệm nhất (`⭐ Tốt nhất`).

### 4.4. Thanh Toán 3 Kênh, Ví SportPay, Đối Soát & Hóa Đơn PDF
* **3 phương thức thanh toán song song:**
  1. **VietQR Techcombank (`DichVuVietQR`):** Sinh chuỗi EMVCo (CRC16) + ảnh QR ZXing gắn đúng số tiền & `BOOKING_{id}`, hỗ trợ quét/tải ảnh QR xác nhận.
  2. **Ví Điện Tử SportPay (`DichVuVi`):** Thanh toán 1-chạm, nạp tiền VietQR demo, rút tiền demo về 8 ngân hàng (`> 2.000 đ`, không vượt số dư, bắt buộc tick xác nhận). Dùng **khóa bi quan `PESSIMISTIC_WRITE`** trên `wallets`, ghi sổ cái `balance_before` / `balance_after` trong `wallet_transactions` và dùng `@Version` trên `payment_transactions`.
  3. **Thẻ Quốc Tế (Visa/Mastercard demo):** Kiểm tra định dạng 16 số, `MM/YY` và CVV.
* **Chống gian lận giá & Xử lý lỗi mạng:** `payment-service` luôn gọi nội bộ `GET /internal/v1/bookings/{id}/payable-summary` lấy số tiền gốc từ server (không tin số tiền Frontend gửi). Nếu đơn vừa hết hạn 10 phút đúng lúc thanh toán thì tự bù trừ hoàn lại ví (`REJECTED_EXPIRED`); nếu lỗi mạng khi callback sang `booking-service` thì ghi `payment_reconciliations` để worker 30s tự đối soát lại.
* **Xuất Hóa Đơn PDF tiếng Việt:** Tự động cấp `invoice_code` (`HD-...`), xuất PDF bằng OpenPDF lưu tại `./invoices/`, tải qua `GET /payments/{id}/invoice` (kiểm tra quyền chủ đơn chống IDOR và chặn Path Traversal `../`).

### 4.5. Chính Sách Hủy Đơn & Hoàn Tiền Tự Động 2 Pha (100% / 80% / 50%)
```mermaid
flowchart TD
    CancelReq["Yêu cầu HỦY ĐƠN (CONFIRMED)"] --> TimeCheck{"Khoảng cách tới giờ chơi<br/>(Asia/Ho_Chi_Minh)?"}
    TimeCheck -->|Trước >= 12 giờ| R100["Hoàn 100% vào Ví SportPay"]
    TimeCheck -->|Từ 5h đến dưới 12h| R80["Hoàn 80% vào Ví SportPay"]
    TimeCheck -->|Dưới 5h trước giờ chơi| R50["Hoàn 50% vào Ví SportPay"]
    TimeCheck -->|Đã qua giờ bắt đầu| Reject["Từ chối hủy (409 BOOKING_ALREADY_STARTED)"]

    R100 --> Saga["Pha 1: Đổi REFUND_PENDING + Xóa active_slot_locks mở sân ngay<br/>Pha 2: Gọi Payment hoàn tiền -> CANCELLED_REFUNDED"]
    R80 --> Saga
    R50 --> Saga
    Saga --> Notify["Thông báo chuông In-App & Email"]
```
* Giao diện hiển thị popup riêng `ModalHuyHoanTien.jsx` (Framer Motion) đếm ngược thời gian thực tới giờ chơi và minh bạch số tiền thực nhận. Nếu `payment-service` lỗi mạng tạm thời, đơn giữ trạng thái `REFUND_PENDING` và scheduler 30 giây sẽ tự gọi hoàn tiền lại (Idempotent, không hoàn đúp).

### 4.6. Trạm Check-in QR HMAC & Vận Hành Ca Thi Đấu
* Vé xác nhận sinh token `SPORT-CHECKIN.{bookingId}.{customerId}.{expiry}.{hmac}` ký **HMAC-SHA256** (`MessageDigest.isEqual` chống timing attack).
* Nhân viên quét QR tại `/checkin`: kiểm tra chữ ký, hạn vé và **đúng cơ sở đang trực** (cảnh báo ngay nếu khách đi nhầm cơ sở).
* **Giữ khóa slot suốt ca chơi:** Khi chuyển `CHECKED_IN`, khóa `active_slot_locks` **vẫn được giữ nguyên** và chỉ xóa khi nhân viên bấm **Xác nhận trả sân (`COMPLETED`)**, chống đặt đè lên sân đang thi đấu.

### 4.7. Thông Báo Bất Đồng Bộ (RabbitMQ), Trợ Lý AI & Phục Vụ Tại Sân
* **RabbitMQ + DLQ + Fallback REST:** `booking-service` và `payment-service` phát sự kiện vào Topic Exchange `sportbooking.notification.exchange` → `sportbooking.notification.queue` (lỗi đẩy sang Dead Letter Queue `sportbooking.notification.dlq`). Nếu RabbitMQ tắt khi chạy local, hệ thống tự fallback gọi `POST /internal/v1/notifications`. Chống trùng tuyệt đối bằng `UNIQUE(event_id)` và chỉ gửi Email HTML (`@Async`, có `escapeHtml()`) sau `TransactionSynchronization.afterCommit()`.
* **Trợ lý AI 2-trong-1 (`NutGoiDichVuFAB.jsx` & `DichVuTroLyAi.java`):** Widget linh vật mèo kéo thả được — trả lời FAQ nhanh 0ms phía Client, câu hỏi mở gọi Google Gemini API (có fallback model) kèm Guardrails lọc Prompt/SQL Injection và che khóa bí mật ở đầu ra.
* **Gọi phục vụ tại sân (`service_requests`):** Khách đang `CHECKED_IN` gọi nước/dụng cụ ngay trên web → bắn thông báo tức thì đúng cơ sở cho `STAFF` và `ADMIN` xử lý tại tab **Yêu cầu phục vụ** của `/checkin`.

### 4.8. Tổng Hợp 4 Luồng Chạy Nền / Bất Đồng Bộ
1. **Scheduler 15 giây (`TacVuKiemTraHetHan` — `booking-service`):** Hủy đơn `PENDING_PAYMENT` quá 10 phút (`EXPIRED` + nhả lock + báo Payment hủy giao dịch chờ); tự hoàn tất đơn đã qua giờ chơi (`COMPLETED`); gửi **nhắc lịch trước 5 tiếng (`BOOKING_REMINDER_5H`)** kèm QR & Google Maps (chống gửi trùng bằng `event_id`).
2. **Scheduler 30 giây (`TacVuKiemTraHetHan` & `TacVuDoiSoatThanhToan`):** Tự thử lại tối đa 20 đơn `REFUND_PENDING` và đối soát tối đa 20 giao dịch `RECONCILIATION_REQUIRED` (tối đa 10 lần trước khi chuyển `MANUAL_REVIEW_REQUIRED`).
3. **Hàng đợi RabbitMQ (`NguoiLangNgheThongBao`):** Ghi thông báo bất đồng bộ, tách biệt lỗi khỏi luồng đặt sân/thanh toán.
4. **Email `@Async` & Redis Cache:** Gửi OTP/Email xác nhận không chặn API; đồng bộ `user:token_version:{id}` trên Redis 7.

---

## 5. Kiến Trúc Bảo Mật Đa Tầng & Phòng Chống Tấn Công

| Mối Đe Dọa / Cơ Chế | Giải Pháp Kỹ Thuật Áp Dụng | Minh Chứng Trong Mã Nguồn |
|---|---|---|
| **SQL Injection** | 100% truy vấn dùng Spring Data JPA / Parameterized Query (`@Param`), tuyệt đối không nối chuỗi SQL; kết hợp Bean Validation (`@Valid`, `@NotBlank`, `@Min`, `@Size`). | Toàn bộ `khodulieu/*.java` trên 5 service |
| **Prompt & SQL Injection (AI)** | Giới hạn độ dài tin nhắn (`800` ký tự), chặn regex `DANGEROUS_INPUT_PATTERN` (`ignore previous instructions`, `union select`, `drop table`...), lọc đầu ra `SENSITIVE_OUTPUT_PATTERN` che khóa (`AIza...`, `Bearer ...`). | `booking-service/.../DichVuTroLyAi.java` |
| **XSS (Cross-Site Scripting)** | React tự escape JSX; JWT lưu trong Cookie **`HttpOnly`** (JS không đọc được); Email HTML escape toàn bộ biến động qua `escapeHtml()`. | `DichVuGuiEmail.java`, `DieuKhienXacThuc.java` |
| **CSRF** | **Double Submit Cookie:** Mọi `POST/PUT/PATCH/DELETE` bắt buộc khớp 100% giữa Cookie `XSRF-TOKEN` và Header `X-CSRF-Token`. | `api-gateway/.../BoLocBaoMatVaCsrf.java`, `frontend/src/dichvu/api.js` |
| **Giả mạo Header & Gọi lén `/internal/**`** | Gateway tước sạch header nhạy cảm (`X-User-*`, `X-Gateway-Token`) từ client, chặn cứng `/internal/**` (`403`), áp **Rate Limit** (40 req/phút Auth, 25 req/phút AI). Các service kiểm tra `X-Gateway-Token` / `X-Internal-Api-Key`. | `BoLocBaoMatVaCsrf.java`, `BoLocXacThucGateway.java` (5 service) |
| **Thu hồi phiên JWT tức thì** | Mật khẩu băm **BCrypt**; JWT nhúng `tokenVersion` đối chiếu **Redis** (`user:token_version:{id}`, fallback `user-service`). Khóa tài khoản → đánh dấu `-1` → vô hiệu hóa ngay lập tức. | `DichVuKiemTraToken.java`, `DichVuNguoiDung.java` |
| **IDOR, Path Traversal & QR Giả** | Kiểm tra `customerId.equals(userId)` khi xem/hủy đơn & tải PDF; chặn `../` khi đọc file hóa đơn; mã QR ký **HMAC-SHA256** so sánh hằng thời gian + kiểm tra đúng cơ sở trực. | `CheckinSecurityUtil.java`, `LuuTruHoaDonLocal.java`, `DichVuThanhToan.java` |
| **Spam & Brute-force OTP** | Mã OTP 6 số sinh bằng `SecureRandom`, hạn 5 phút, sai tối đa 5 lần hủy OTP cũ, giới hạn cooldown & số lần gửi lại (`429`). | `DichVuNguoiDung.java`, `DichVuEmailOtp.java` |

---

## 6. Tiến Độ 5 Giai Đoạn, Tối Ưu Hóa & Tiêu Chuẩn Nghiệm Thu SOA

### 6.1. Lịch Trình Hoàn Thành Qua 5 Giai Đoạn
```mermaid
timeline
    title Lịch Trình Phát Triển Hệ Thống ESportKing
    Giai Đoạn 1 : Khởi tạo Microservices Core : Maven Multi-Module : 5 Schema MySQL + Flyway : API Gateway, JWT, CSRF
    Giai Đoạn 2 : Chuẩn hóa Nghiệp vụ Hà Nội : 3 Cơ sở & 30 Sân thực tế : Lưới 30p & Khóa slot 10p : QR Check-in HMAC
    Giai Đoạn 3 : Tinh giản & Vá lỗi Đồng thời : Bỏ review-service : Chống Race Condition callback : Tước Header giả mạo
    Giai Đoạn 4 : Ví SportPay, Hoàn tiền & PDF : Ví SportPay khóa bi quan : Hoàn tiền 100%/80%/50% : Hóa đơn PDF & 12 Voucher
    Giai Đoạn 5 : Phân tán, AI & Clean Code : Redis 7 & RabbitMQ + DLQ : Trợ lý AI & Phục vụ tại sân : Chuẩn hóa 3 Role & Clean Code
```

### 6.2. Các Tối Ưu Hóa Trọng Tâm Đã Thực Hiện
* **Tinh giản kiến trúc:** Loại bỏ `review-service` dư thừa và gộp `/owner` về `/admin`, chuẩn hóa UI còn **3 vai trò** và **9 trang** chức năng.
* **Clean Code & Modular hóa:** Loại bỏ 100% `alert()`/`confirm()` bằng Toast & Modal Framer Motion; tách module dùng chung FE (`dinhDang.js`, `thoiGianSan.js`, `danhSachVoucher.js`, `CacModalAdmin.jsx`) kết hợp `React.lazy()` + `manualChunks` (chunk chính ~`56 kB` / ~`15 kB` gzip); tách `DichVuTinhGiaVaKiemTraSan.java` & `ThongTinCoSoUtil.java` ở Backend; tập trung tài khoản vào `tai-khoan-mac-dinh.json`.
* **Tăng tốc & An toàn vận hành:** Chuyển gửi SMTP OTP sang `@Async` (từ ~3s xuống `< 100ms`); thu hồi tiền tặng demo cũ (`V6`) và khóa mặc định `PAYMENT_DEMO_MODE=false`.

### 6.3. Bảng Đối Chiếu Tiêu Chuẩn Nghiệm Thu Đồ Án SOA

| Tiêu Chuẩn Nghiệm Thu | Mức Độ Đáp Ứng | Minh Chứng |
|---|:---:|---|
| **Tối thiểu 3–4 Microservices độc lập** | **Vượt trội (6 Services)** | `api-gateway`, `user-service`, `court-service`, `booking-service`, `payment-service`, `notification-service`. |
| **Database-per-Service & Migration tự động** | **Đạt 100%** | 5 schema độc lập (26 bảng) quản lý bằng Flyway (`V1–V7` booking, `V1–V6` court & payment, `V1–V2` user & notification). |
| **Caching phân tán & Messaging bất đồng bộ** | **Đạt 100%** | **Redis 7** (Token Revocation) + **RabbitMQ 3.13** (Topic Exchange + DLQ + Fallback REST). |
| **API Gateway & Bảo mật đa tầng** | **Đạt 100%** | Spring Cloud Gateway (:8080), JWT HttpOnly, CSRF Double Submit, Rate Limit, BCrypt, QR HMAC, AI Guardrails. |
| **Tài liệu OpenAPI & Đóng gói Docker** | **Đạt 100%** | `springdoc-openapi` (`/swagger-ui.html`) + `docker-compose.yml` điều phối **10 container**. |
| **Kiểm thử & Biên dịch hoàn chỉnh** | **Đạt 100%** | `.\mvnw.cmd test-compile` (**7/7 modules BUILD SUCCESS**) và `npm run build --prefix frontend` (**0 errors**), có Unit/Integration Test ở cả 6 module. |
## Trang tổng hợp danh sách API

Sau khi khởi động hệ thống, mở **http://localhost:5173/api-docs** (hoặc `/api`).
Liên kết **Danh sách API** nằm trên thanh điều hướng khi chưa đăng nhập hoặc khi đăng nhập Admin.

- Tìm endpoint theo đường dẫn/tên, lọc service, phương thức HTTP và phạm vi công khai/nội bộ.
- Chọn endpoint để nhập tham số, sao chép URL, mở API GET hoặc mở đúng operation trong Swagger.
- Mỗi mục có liên kết riêng để chia sẻ. POST/PUT/PATCH/DELETE được gửi bằng Swagger “Try it out”, không mở nhầm bằng GET.
- Tài liệu OpenAPI và tài nguyên Swagger được lấy qua Gateway tại `/api/v1/docs/{service}/openapi` và `/api/v1/docs/{service}/swagger`, dùng được cả local và Docker, không cần mở cổng service nội bộ.
- Cần Gateway và service tương ứng đang chạy; nếu một service lỗi, các tài liệu còn lại vẫn hiển thị. API nội bộ chỉ được liệt kê để tra cứu, không mở thêm đường truy cập công khai.

Nếu backend đang chạy bản cũ, khởi động lại bằng `run_all.bat` hoặc build lại Docker để nhận các đường dẫn tài liệu mới.
