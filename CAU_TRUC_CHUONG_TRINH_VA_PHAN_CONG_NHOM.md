# ESportKing — Cấu Trúc Chương Trình & Phân Công Nhóm (5 Thành Viên)

> **Đồ án môn học:** Phát triển Phần mềm Hướng Dịch vụ (SOA & Microservices)  
> **Trường / Khoa:** Trường Đại học Kiến trúc Hà Nội — Khoa Công nghệ Thông tin  
> **Lớp / Nhóm:** 23CN1 — Nhóm 7 | **GVHD:** ThS. TS. Nguyễn Hồng Thanh  
> **Liên kết tài liệu:** Xem hướng dẫn chạy & đặc tả nghiệp vụ tại **[README.md](README.md)** | Xem lời thoại thuyết trình, Demo 7 bước & Q&A tại **[KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md](KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md)**

---

## MỤC LỤC

1. [Tổng Quan Cấu Trúc Thư Mục Chương Trình](#1-tổng-quan-cấu-trúc-thư-mục-chương-trình)
2. [Quy Ước Phân Tầng Package & Kiến Trúc Frontend](#2-quy-ước-phân-tầng-package--kiến-trúc-frontend)
3. [Sơ Đồ & Bảng Phân Công Chi Tiết 5 Thành Viên (Nhóm 7)](#3-sơ-đồ--bảng-phân-công-chi-tiết-5-thành-viên-nhóm-7)
4. [Chi Tiết Cấu Trúc & Nhiệm Vụ Từng Microservice](#4-chi-tiết-cấu-trúc--nhiệm-vụ-từng-microservice)
5. [Tổng Quan Thiết Kế 5 Schema CSDL (26 Bảng) & Khóa Ngoại](#5-tổng-quan-thiết-kế-5-schema-csdl-26-bảng--khóa-ngoại)
6. [Quy Trình Ghép Nối & Hợp Nhất Code Về Chủ Nhóm](#6-quy-trình-ghép-nối--hợp-nhất-code-về-chủ-nhóm)

---

## 1. Tổng Quan Cấu Trúc Thư Mục Chương Trình

Dự án tổ chức theo mô hình **Maven Multi-Module (`sport-booking-parent`)** cho 6 dịch vụ Java Spring Boot 3.3.2 (Java 21), kết hợp 1 ứng dụng SPA **React 18 + Vite** và bộ điều phối **Docker Compose (10 container)**:

```text
Đồ Án Môn Phát Triển Phần Mềm Hướng DV/
├── pom.xml                                  # Parent POM quản lý tập trung 6 module backend
├── mvnw.cmd                                 # Maven Wrapper (không cần cài Maven toàn cục)
├── docker-compose.yml                       # Điều phối 10 container (MySQL, Redis, RabbitMQ, 6 services, Frontend)
├── docker/mysql/init.sql                    # Khởi tạo 5 schema DB độc lập + tài khoản sport_user
├── .env / .env.example                      # Biến môi trường (DB, JWT, Internal API Key, Demo Mode, Gemini AI, SMTP)
├── tai-khoan-mac-dinh.json                  # Cấu hình tập trung 5 tài khoản mẫu (đồng bộ FE & user-service)
├── run_all.bat                              # Script khởi động 1-click toàn hệ thống trên Windows
├── reset_demo_data.bat                      # Script làm sạch dữ liệu phát sinh trước khi bảo vệ
├── share_online.bat                         # Script mở link demo HTTPS công khai qua Cloudflare Tunnel
├── scripts/serve-web.mjs                    # Web server phục vụ bản build frontend + proxy /api/v1 (port 4173)
├── invoices/                                # Thư mục lưu trữ Hóa đơn PDF tiếng Việt (mount volume trong Docker)
├── logs/                                    # Log riêng từng microservice khi chạy local qua run_all.bat
│
├── api-gateway/                             # [TV1 - Chủ nhóm] Port 8080 | Gateway, JWT, CSRF, Rate Limit, Redis
├── user-service/                            # [TV1 - Chủ nhóm] Port 8081 | Schema: user_db (2 bảng)
├── court-service/                           # [TV2] Port 8082 | Schema: court_db (8 bảng)
├── booking-service/                         # [TV3] Port 8083 | Schema: booking_db (9 bảng)
├── payment-service/                         # [TV4] Port 8084 | Schema: payment_db (6 bảng)
├── notification-service/                    # [TV5] Port 8085 | Schema: notification_db (1 bảng)
│
├── frontend/                                # [Chủ nhóm tổng hợp UI] React 18 + Vite + Tailwind (Port 5173)
│   ├── public/images/                       # Ảnh thực tế 30 sân (4 bộ môn) & linh vật AI (ai-mascot.webp)
│   └── src/
│       ├── dichvu/api.js                    # Lớp gọi API tập trung qua API Gateway (/api/v1) + CSRF header
│       ├── hangso/                          # Dữ liệu cấu hình cơ sở, danhSachVoucher.js & dịch vụ tại sân
│       ├── tienich/                         # dinhDang.js (VNĐ/QR/Web Audio), thoiGianSan.js, thongBao.js
│       ├── thanhphan/                       # ThanhDieuHuong, ModalViDienTu, ModalHuyHoanTien, ToastThongBao, NutGoiDichVuFAB, admin/CacModalAdmin
│       └── trang/                           # 9 trang chức năng tinh gọn (Customer, Staff, Admin)
│
└── Tài liệu đồ án (3 file *.md chuẩn hóa)
    ├── README.md
    ├── CAU_TRUC_CHUONG_TRINH_VA_PHAN_CONG_NHOM.md
    └── KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md
```

---

## 2. Quy Ước Phân Tầng Package & Kiến Trúc Frontend

### 2.1. Phân tầng thống nhất trong các Microservice Java
Mọi microservice đều tuân thủ kiến trúc phân lớp rõ ràng để cả nhóm đọc và bảo trì chéo thuận tiện:
* `dieukhien/` *(Controller)*: Tiếp nhận REST API công khai và API nội bộ (`/internal/v1/**`).
* `dichvu/` *(Service)*: Xử lý logic nghiệp vụ, giao dịch `@Transactional` và gọi liên dịch vụ (`RestClient` / `RabbitTemplate`).
* `khodulieu/` *(Repository)*: Truy vấn CSDL bằng Spring Data JPA (Parameterized Queries).
* `thucthe/` *(Entity & Enum)*: Ánh xạ bảng dữ liệu trong schema riêng của từng service.
* `dulieu/` *(DTO)*: Request / Response JSON có Bean Validation (`@Valid`).
* `cauhinh/` *(Config)*: `BoLocXacThucGateway`, cấu hình bảo mật, RabbitMQ, khởi tạo dữ liệu mẫu.
* `baomat/` / `vietqr/` / `hoadon/` / `tacvu/`: Các package chuyên biệt theo miền nghiệp vụ (QR HMAC, VietQR EMVCo, OpenPDF, Scheduler đối soát).
* `ngoaile/` *(Exception)*: Ngoại lệ nghiệp vụ `LoiNghiepVu` và `@RestControllerAdvice` (`XuLyLoiHeThong`).
* `src/main/resources/db/migration/`: Script **Flyway Migration** tự động tạo bảng và seed dữ liệu.

### 2.2. Kiến trúc Frontend SPA (9 Trang Tinh Gọn)
* **9 trang chức năng** (đã gộp `/owner`, `/quan-ly-san` vào `/admin`, tải lười bằng `React.lazy()` + `<Suspense>`):
  `TrangChu`, `TrangTimSan`, `TrangChiTietSan`, `TrangThanhToan`, `TrangVeCuaToi`, `TrangHoSoCaNhan`, `TrangDangNhapDangKy`, `TrangQuetCheckIn`, `TrangQuanTriAdmin`.
* **Thành phần nổi bật:** `ThanhDieuHuong` (chuông thông báo + pill Ví), `ModalViDienTu` (React Portal), `ModalHuyHoanTien` (Framer Motion), `ToastThongBao` (thay 100% `alert()`/`confirm()`), `NutGoiDichVuFAB` (Widget AI + Gọi phục vụ tại sân), `admin/CacModalAdmin`.

---

## 3. Sơ Đồ & Bảng Phân Công Chi Tiết 5 Thành Viên (Nhóm 7)

```mermaid
flowchart TB
    subgraph LEAD["Chủ Nhóm — TV1 (Nguyễn Xuân Diệu)"]
        GW["<b>api-gateway (:8080)</b><br/>Định tuyến, JWT, CSRF, Rate Limit, Redis"]
        US["<b>user-service (:8081)</b><br/>user_db | Tài khoản, OTP, RBAC"]
        INFRA["<b>Tổng hợp Hạ tầng & Frontend</b><br/>Parent POM, Docker (10 containers), React SPA"]
    end

    subgraph MEMBERS["4 Thành Viên — 4 Microservice Nghiệp Vụ Độc Lập"]
        TV2["TV2: Lê Huy Hoàng<br/><b>court-service (:8082)</b><br/>court_db"]
        TV3["TV3: Lê Quang Trung<br/><b>booking-service (:8083)</b><br/>booking_db"]
        TV4["TV4: Trần Văn Bảo<br/><b>payment-service (:8084)</b><br/>payment_db"]
        TV5["TV5: Nguyễn Trần Tuấn Anh<br/><b>notification-service (:8085)</b><br/>notification_db"]
    end

    INFRA --> GW
    GW --> US
    GW --> TV2
    GW --> TV3
    GW --> TV4
    GW --> TV5
```

| STT | Thành viên (Lớp 23CN1 — Nhóm 7) | MSV | Service Phụ Trách | Port | Schema DB | Trọng tâm Nghiệp vụ & Bàn giao |
|:---:|---|---|---|---:|---|---|
| **1** | **Nguyễn Xuân Diệu** *(Chủ nhóm)* | `2355010036` | `api-gateway` + `user-service` + Hạ tầng/FE | `8080`, `8081`, `5173` | Redis + `user_db` (2 bảng) | Cổng định tuyến 14 nhóm route, bảo mật JWT/CSRF/Rate Limit, đăng ký OTP `@Async`, thu hồi phiên Redis, Parent POM, Docker Compose (10 containers) & tích hợp Frontend. |
| **2** | **Lê Huy Hoàng** | `2355010084` | `court-service` | `8082` | `court_db` (8 bảng) | Danh mục 3 cơ sở Hà Nội, 4 môn thể thao, 10 loại hình sân, 30 sân thi đấu, tiện ích, giờ mở cửa, bảng giá giờ vàng, API nội bộ đơn lẻ & `batch-configuration`. |
| **3** | **Lê Quang Trung** | `2355010200` | `booking-service` | `8083` | `booking_db` (9 bảng) | Lưới 30p, khóa chống đặt trùng `active_slot_locks`, idempotency, báo giá & 12 voucher, sân yêu thích, hủy hoàn tiền 2 pha, QR Check-in HMAC, Trợ lý AI Gemini, phục vụ tại sân & 2 scheduler nền. |
| **4** | **Trần Văn Bảo** | — | `payment-service` | `8084` | `payment_db` (6 bảng) | Thanh toán VietQR EMVCo, Visa demo, Ví SportPay (`PESSIMISTIC_WRITE`), hoàn tiền idempotent, đối soát tự động 30s (`payment_reconciliations`), xuất & lưu Hóa đơn PDF tiếng Việt. |
| **5** | **Nguyễn Trần Tuấn Anh** | `2355010012` | `notification-service` | `8085` | `notification_db` (1 bảng) | RabbitMQ Topic Exchange + Dead Letter Queue, chống trùng `event_id`, Fallback REST nội bộ, hộp thư In-App (`read-all`), gửi Email HTML `@Async` sau `afterCommit()`. |

---

## 4. Chi Tiết Cấu Trúc & Nhiệm Vụ Từng Microservice

### 4.1. Thành viên 1 (Chủ nhóm) — `api-gateway` (:8080), `user-service` (:8081) & Tổng Hợp
* **`api-gateway/` (Spring Cloud Gateway Reactive):**
  * `CauHinhDinhTuyen.java`: Ánh xạ 14 nhóm đường dẫn `/api/v1/**` (`stripPrefix(2)`) tới 5 service `8081–8085` và cấu hình CORS (`allowCredentials=true`).
  * `BoLocBaoMatVaCsrf.java`: Chặn `/internal/**` (`403`), Rate Limit (`/auth/**` 40 req/p, `/bookings/assistant/**` 25 req/p), tước header giả mạo (`X-User-*`, `X-Gateway-Token`), kiểm tra Double-Submit CSRF và gắn header tin cậy xuống downstream.
  * `DichVuKiemTraToken.java`: Giải mã JWT từ Cookie `access_token`, kiểm tra `user:token_version:{id}` trên **Redis** (fallback REST sang `user-service`).
  * **Test:** `KiemThuBoLocCongApiTest.java`.
* **`user-service/` (`user_db` — Flyway `V1`–`V2`):**
  * **Controllers:** `DieuKhienXacThuc` (`/auth/**`), `DieuKhienNguoiDung` (`/users/**`), `DieuKhienNoiBoNguoiDung` (`/internal/v1/users/{id}/token-version`, `/contact`).
  * **Services & Config:** `DichVuNguoiDung`, `DichVuJwt`, `DichVuEmailOtp` (`@Async`), `BoLocXacThucGateway`, `CauHinhBaoMat` (BCrypt), `KhoiTaoDuLieuMau` (nạp `tai-khoan-mac-dinh.json`).
  * **Test:** `KiemThuXacThuc.java`.
* **Tổng hợp Hệ thống:** Quản lý Parent `pom.xml`, `docker-compose.yml` (10 containers), `docker/mysql/init.sql`, các script vận hành (`run_all.bat`, `reset_demo_data.bat`, `share_online.bat`), tích hợp toàn bộ `frontend/` và rà soát Clean Code trước khi nghiệm thu.

### 4.2. Thành viên 2 — `court-service` (:8082)
* **Schema:** `court_db` — Flyway `V1`–`V6` (khởi tạo 3 cơ sở, 30 sân thực tế, dọn dữ liệu legacy).
* **Controllers:** `DieuKhienCumSan` (`/venues/**`), `DieuKhienSanCon` (`/courts/**`), `DieuKhienMonTheThao` (`/sports/**`), `DieuKhienNoiBoSan` (`/internal/v1/courts/{id}/booking-configuration` & `/batch-configuration`).
* **Services & Config:** `DichVuCumSan`, `DichVuSanCon`, `BoLocXacThucGateway`, `KhoiTaoDuLieuSanMau`.
* **Đặc điểm kiến trúc:** Dịch vụ tầng lá (**leaf service**), không gọi sang service khác, đảm bảo hiệu năng tra cứu sân luôn ổn định.
* **Test:** `KiemThuPhanLoaiSan.java`.

### 4.3. Thành viên 3 — `booking-service` (:8083)
* **Schema:** `booking_db` — Flyway `V1`–`V7` (đơn đặt, slot, snapshot giá, khóa slot, idempotency, 12 voucher, phục vụ tại sân, voucher thành viên & sân yêu thích).
* **Controllers:** `DieuKhienDatSan`, `DieuKhienKhaDung`, `DieuKhienNoiBoDatSan` (`/payable-summary`, `/payment-confirmation`), `DieuKhienYeuCauDichVu`, `DieuKhienThanhVienVaYeuThich`, `DieuKhienTroLyAi`.
* **Services & Utilities:** `DichVuDatSan`, `DichVuTinhGiaVaKiemTraSan`, `DichVuKhaDung`, `TacVuKiemTraHetHan` (scheduler 15s & 30s), `DichVuThanhVienVaYeuThich`, `DichVuTroLyAi` (Gemini + Guardrails), `CheckinSecurityUtil` (HMAC-SHA256), `ThongTinCoSoUtil`, cùng 3 client nội bộ (`DichVuGoiSanNoiBo`, `DichVuGoiThanhToanNoiBo`, `DichVuGoiThongBaoNoiBo`).
* **Tests:** `KiemThuChongDatTrung.java`, `KiemThuBaoMatAiVaCheckinTest.java`, `KiemThuThanhVienVaYeuThichTest.java`.

### 4.4. Thành viên 4 — `payment-service` (:8084)
* **Schema:** `payment_db` — Flyway `V1`–`V6` (giao dịch thanh toán, lần thử, đối soát, hoàn tiền, ví, sổ cái ví, thu hồi tiền tặng legacy).
* **Controllers:** `DieuKhienThanhToan` (`/payments/**`, tải hóa đơn PDF, thống kê doanh thu Admin), `DieuKhienVi` (`/payments/wallet/**`), `DieuKhienVietQR` (sinh/quét QR Techcombank), `DieuKhienNoiBoThanhToan` (`/reject-pending`, `/refund`).
* **Services & Modules:** `DichVuThanhToan`, `DichVuVi` (`PESSIMISTIC_WRITE`), `DichVuVietQR` + `CauHinhNganHangTechcombank`, `DichVuXuatHoaDonPdf` + `LuuTruHoaDonLocal` (OpenPDF + chống Path Traversal), `TacVuDoiSoatThanhToan` (scheduler 30s), `DichVuGoiDatSanNoiBo`, `DichVuGoiThongBaoNoiBo`.
* **Tests:** `KiemThuThanhToan.java`, `KiemThuKhoDuLieuThanhToanTest.java`, `KiemThuViVaHoaDonPdfTest.java`.

### 4.5. Thành viên 5 — `notification-service` (:8085)
* **Schema:** `notification_db` — Flyway `V1`–`V2` (thông báo + khóa duy nhất `event_id`).
* **Controllers:** `DieuKhienThongBao` (`/notifications/me`, `/unread-count`, `/{id}/read`, `/read-all`), `DieuKhienNoiBoThongBao` (Fallback REST `POST /internal/v1/notifications`).
* **Services & Messaging:** `CauHinhRabbitMq` (Topic Exchange + Queue + Dead Letter Queue), `NguoiLangNgheThongBao` (`@RabbitListener`), `DichVuThongBao` (chống trùng `event_id` + hook `afterCommit()`), `DichVuGuiEmail` (`@Async` + `escapeHtml()`), `DichVuGoiUserNoiBo`.
* **Test:** `KiemThuThongBaoTest.java`.

---

## 5. Tổng Quan Thiết Kế 5 Schema CSDL (26 Bảng) & Khóa Ngoại

Hệ thống **không đặt bất kỳ `FOREIGN KEY` vật lý nào chéo giữa 5 schema** để giữ tính độc lập triển khai (loose coupling). Mọi liên kết chéo service đều là liên kết logic qua ID (`user_id`, `customer_id`, `owner_id`, `court_id`, `booking_id`) và xác thực qua API nội bộ (`/internal/v1/**`).

| Schema | Số bảng | Flyway | Danh sách bảng | Khóa ngoại (FK) nội bộ & Ràng buộc nổi bật |
|---|---:|---|---|---|
| **`user_db`** | 2 | `V1–V2` | `users`, `otps` | Không FK nội bộ; `UNIQUE(email)`, index `(email, verified)`. |
| **`court_db`** | 8 | `V1–V6` | `sport_types`, `court_type_catalog`, `venues`, `courts`, `operating_hours`, `price_rules`, `amenities`, `venue_amenities` | **4 FK vật lý nội bộ:** `court_type_catalog → sport_types`, `courts → court_type_catalog`, `venue_amenities → venues/amenities (CASCADE)`. |
| **`booking_db`** | 9 | `V1–V7` | `bookings`, `booking_slots`, `booking_price_lines`, `active_slot_locks`, `booking_idempotency`, `vouchers`, `service_requests`, `user_vouchers`, `user_favorites` | Quản lý nhất quán bằng `@Transactional` + `UNIQUE`: `uk_active_slot_lock (court_id, booking_date, slot_start)` chống đặt trùng, `uk_customer_idempotency` chống bấm đúp. |
| **`payment_db`** | 6 | `V1–V6` | `payment_transactions`, `payment_attempts`, `payment_reconciliations`, `refunds`, `wallets`, `wallet_transactions` | Bảo vệ bằng ACID `@Transactional`, `PESSIMISTIC_WRITE` trên `wallets`, `@Version` trên `payment_transactions`, `UNIQUE(booking_id)`, `UNIQUE(user_id)`, `UNIQUE(invoice_code)`. |
| **`notification_db`** | 1 | `V1–V2` | `notifications` | 1 bảng tối ưu high-throughput; `UNIQUE INDEX uk_notifications_event_id` chống trùng thông báo; index `(user_id, created_at DESC)`. |

*(Chi tiết từng cột và đường dẫn file của mỗi bảng xem tại mục 3–7 của [KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md](KICH_BAN_THUYET_TRINH_5_NGUOI_MICROSERVICES.md)).*

---

## 6. Quy Trình Ghép Nối & Hợp Nhất Code Về Chủ Nhóm

1. **Bước 1 — Chốt Hợp đồng API (API Contract):** Chủ nhóm chốt trước URL prefix (`/api/v1/auth`, `/venues`, `/courts`, `/bookings`, `/payments`, `/notifications`), cặp header tin cậy (`X-Gateway-Token`, `X-User-Id`, `X-User-Role`, `X-Internal-Api-Key`), định dạng JSON và tên Exchange/Queue RabbitMQ.
2. **Bước 2 — Phát triển song song 5 Module:** Các thành viên code và viết Unit/Integration Test độc lập trên từng module tương ứng (`court-service`, `booking-service`, `payment-service`, `notification-service`, `user-service` + `api-gateway`).
3. **Bước 3 — Tích hợp qua `api-gateway`:** Chủ nhóm hợp nhất 6 module vào Parent `pom.xml`, cấu hình định tuyến & bộ lọc bảo mật tại `api-gateway`, kiểm tra các luồng gọi chéo (`Booking → Court`, `Booking ↔ Payment`, `Booking/Payment → RabbitMQ → Notification → User`).
4. **Bước 4 — Đóng gói & Kiểm chứng tổng thể:** Chạy `.\mvnw.cmd test-compile`, `npm run build --prefix frontend`, kiểm thử bằng `.\run_all.bat` / `docker compose up --build -d` và chạy `.\reset_demo_data.bat` trước buổi bảo vệ.
