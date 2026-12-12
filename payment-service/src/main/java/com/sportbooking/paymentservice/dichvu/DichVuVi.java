package com.sportbooking.paymentservice.dichvu;

import com.sportbooking.paymentservice.dulieu.*;
import com.sportbooking.paymentservice.hoadon.DichVuXuatHoaDonPdf;
import com.sportbooking.paymentservice.khodulieu.KhoDoiSoatThanhToan;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichThanhToan;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichVi;
import com.sportbooking.paymentservice.khodulieu.KhoThongTinVi;
import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import com.sportbooking.paymentservice.thucthe.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DichVuVi {

    private final KhoThongTinVi khoThongTinVi;
    private final KhoGiaoDichVi khoGiaoDichVi;
    private final KhoGiaoDichThanhToan khoGiaoDichThanhToan;
    private final KhoDoiSoatThanhToan khoDoiSoatThanhToan;
    private final DichVuGoiDatSanNoiBo dichVuGoiDatSanNoiBo;
    private final DichVuGoiThongBaoNoiBo dichVuGoiThongBaoNoiBo;
    private final DichVuXuatHoaDonPdf dichVuXuatHoaDonPdf;
    private final TransactionTemplate transactionTemplate;

    private static final BigDecimal INITIAL_BALANCE = BigDecimal.ZERO;
    private static final BigDecimal MIN_TOPUP = new BigDecimal("10000");

    @Value("${app.payment.demo-mode:false}")
    private boolean demoMode;

    @Value("${app.payment.max-demo-topup:5000000}")
    private BigDecimal maxDemoTopup = new BigDecimal("5000000");

    @Transactional
    public ThongTinVi layHoacTaoVi(Long userId) {
        return khoThongTinVi.findByUserId(userId).orElseGet(() -> {
            int inserted = khoThongTinVi.insertIgnoreWallet(userId, INITIAL_BALANCE);
            ThongTinVi moi = khoThongTinVi.findByUserId(userId)
                    .orElseThrow(() -> new LoiNghiepVu(HttpStatus.INTERNAL_SERVER_ERROR, "WALLET_INIT_FAILED",
                            "Không thể khởi tạo ví cho tài khoản."));
            if (inserted > 0) {
                log.info("Khoi tao vi moi cho userId={} voi so du khoi diem: 0 VND", userId);
            }
            return moi;
        });
    }

    @Transactional
    public TraVeThongTinVi layChiTietVi(Long userId) {
        ThongTinVi vi = layHoacTaoVi(userId);
        List<TraVeGiaoDichVi> recent = khoGiaoDichVi.findTop10ByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(TraVeGiaoDichVi::tuThucThe)
                .collect(Collectors.toList());
        TraVeThongTinVi result = TraVeThongTinVi.tuThucThe(vi, recent);
        result.setDemoMode(demoMode);
        return result;
    }

    @Transactional
    public TraVeGiaoDichVi rutTien(Long userId, YeuCauRutTien yeuCau) {
        if (!demoMode) {
            throw new LoiNghiepVu(HttpStatus.FORBIDDEN, "DEMO_MODE_DISABLED",
                    "Rút tiền demo đã tắt. Hệ thống chưa tích hợp chuyển tiền ngân hàng thực tế.");
        }
        if (yeuCau.getAmount() == null || yeuCau.getAmount().compareTo(new BigDecimal("2000")) <= 0) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Số tiền rút phải lớn hơn 2.000 VNĐ.");
        }

        ThongTinVi vi = khoThongTinVi.findByUserIdWithLock(userId)
                .orElseGet(() -> layHoacTaoVi(userId));

        if (vi.getBalance().compareTo(yeuCau.getAmount()) < 0) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INSUFFICIENT_BALANCE",
                    String.format("Số dư ví không đủ để rút tiền. Hiện có: %,d đ, yêu cầu: %,d đ.",
                            vi.getBalance().longValue(), yeuCau.getAmount().longValue()));
        }

        BigDecimal before = vi.getBalance();
        BigDecimal after = before.subtract(yeuCau.getAmount());
        vi.setBalance(after);
        khoThongTinVi.save(vi);

        String moTa = String.format("Rút tiền về STK %s - %s (%s)",
                yeuCau.getAccountNumber().trim(),
                yeuCau.getBankName().trim(),
                yeuCau.getAccountName().trim().toUpperCase());

        GiaoDichVi tx = GiaoDichVi.builder()
                .walletId(vi.getId())
                .userId(userId)
                .type(LoaiGiaoDichVi.WITHDRAW)
                .amount(yeuCau.getAmount())
                .balanceBefore(before)
                .balanceAfter(after)
                .description(moTa)
                .referenceId("WD-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                .build();
        tx = khoGiaoDichVi.save(tx);

        String tbTieuDe = "Rút tiền về ngân hàng thành công";
        String tbNoiDung = String.format("Đã chuyển thành công %,d đ vào tài khoản %s - %s (%s). Số dư ví còn lại: %,d đ.",
                yeuCau.getAmount().longValue(),
                yeuCau.getAccountNumber(),
                yeuCau.getBankName(),
                yeuCau.getAccountName(),
                after.longValue());
        String refId = String.valueOf(tx.getId());
        guiThongBaoSauCommit(() -> dichVuGoiThongBaoNoiBo.guiThongBao(userId, tbTieuDe, tbNoiDung, "WITHDRAW_SUCCESS", refId));

        return TraVeGiaoDichVi.tuThucThe(tx);
    }

    @Transactional
    public TraVeGiaoDichVi napTien(Long userId, BigDecimal soTien, String phuongThuc) {
        return napTien(userId, soTien, phuongThuc, null);
    }

    @Transactional
    public TraVeGiaoDichVi napTien(Long userId, BigDecimal soTien, String phuongThuc, String idempotencyKey) {
        if (!demoMode) {
            throw new LoiNghiepVu(HttpStatus.FORBIDDEN, "DEMO_MODE_DISABLED",
                    "Chế độ nạp ví demo đã bị tắt trên môi trường hiện tại.");
        }

        if (soTien == null || soTien.compareTo(MIN_TOPUP) < 0) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_AMOUNT", "Số tiền nạp tối thiểu là 10.000 VNĐ.");
        }

        if (maxDemoTopup != null && soTien.compareTo(maxDemoTopup) > 0) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "TOPUP_LIMIT_EXCEEDED",
                    String.format("Số tiền nạp demo tối đa mỗi lần là %,d VNĐ.", maxDemoTopup.longValue()));
        }

        String refId = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? "TOP-IDEM-" + idempotencyKey.trim().substring(0, Math.min(idempotencyKey.trim().length(), 60))
                : "TOP-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        ThongTinVi vi = khoThongTinVi.findByUserIdWithLock(userId)
                .orElseGet(() -> layHoacTaoVi(userId));

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<GiaoDichVi> existing = khoGiaoDichVi.findByUserIdAndReferenceId(userId, refId);
            if (existing.isPresent()) {
                return TraVeGiaoDichVi.tuThucThe(existing.get());
            }
        }

        BigDecimal before = vi.getBalance();
        BigDecimal after = before.add(soTien);
        vi.setBalance(after);
        khoThongTinVi.save(vi);

        String moTa = "Nạp tiền vào ví qua " + (phuongThuc != null && !phuongThuc.isBlank() ? phuongThuc : "Chuyển khoản (Demo)");

        GiaoDichVi tx = GiaoDichVi.builder()
                .walletId(vi.getId())
                .userId(userId)
                .type(LoaiGiaoDichVi.TOP_UP)
                .amount(soTien)
                .balanceBefore(before)
                .balanceAfter(after)
                .description(moTa)
                .referenceId(refId)
                .build();
        tx = khoGiaoDichVi.save(tx);

        String txIdStr = String.valueOf(tx.getId());
        String msg = String.format("Bạn vừa nạp thành công %,d đ vào ví. Số dư hiện tại: %,d đ.",
                soTien.longValue(), after.longValue());
        guiThongBaoSauCommit(() -> dichVuGoiThongBaoNoiBo.guiThongBao(
                userId, "Nạp tiền vào Ví ESportKing thành công", msg, "WALLET_TOPUP", txIdStr));

        return TraVeGiaoDichVi.tuThucThe(tx);
    }

    @Transactional
    public void hoanTienVaoVi(Long userId, BigDecimal soTien, Long bookingId, String lyDo) {
        if (userId == null || soTien == null || soTien.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        ThongTinVi vi = khoThongTinVi.findByUserIdWithLock(userId)
                .orElseGet(() -> layHoacTaoVi(userId));

        BigDecimal before = vi.getBalance();
        BigDecimal after = before.add(soTien);
        vi.setBalance(after);
        khoThongTinVi.save(vi);

        GiaoDichVi tx = GiaoDichVi.builder()
                .walletId(vi.getId())
                .userId(userId)
                .type(LoaiGiaoDichVi.REFUND)
                .amount(soTien)
                .balanceBefore(before)
                .balanceAfter(after)
                .description(lyDo != null ? lyDo : ("Hoàn tiền đơn đặt #" + bookingId))
                .referenceId("REFUND-" + bookingId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .build();
        khoGiaoDichVi.save(tx);
        log.info("Da hoan tien {} vao vi cho userId={} theo bookingId={}", soTien, userId, bookingId);
    }

    public TraVeGiaoDichThanhToan thanhToanBangVi(Long userId, Long bookingId) {
        // 1. Dam bao co ban ghi GiaoDichThanhToan (goi Booking Service ben ngoai DB transaction)
        if (khoGiaoDichThanhToan.findByBookingId(bookingId).isEmpty()) {
            TraVeThanhToanNoiBo summary = dichVuGoiDatSanNoiBo.layThongTinThanhToan(bookingId);
            if (summary.getCustomerId() != null && !summary.getCustomerId().equals(userId)) {
                throw new LoiNghiepVu(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn không có quyền thanh toán đơn đặt sân của người khác.");
            }
            if (!"PENDING_PAYMENT".equals(summary.getStatus())
                    || (summary.getExpiredAt() != null && summary.getExpiredAt().isBefore(Instant.now()))) {
                throw new LoiNghiepVu(HttpStatus.CONFLICT, "BOOKING_NOT_PAYABLE",
                        "Đơn đặt không ở trạng thái có thể thanh toán hoặc đã hết hạn.");
            }
            try {
                transactionTemplate.execute(s -> {
                    if (khoGiaoDichThanhToan.findByBookingId(bookingId).isEmpty()) {
                        String walletRef = "WALLET-" + bookingId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                        GiaoDichThanhToan moi = GiaoDichThanhToan.builder()
                                .bookingId(bookingId)
                                .customerId(userId)
                                .amount(summary.getTotalAmount())
                                .currency(summary.getCurrency() != null ? summary.getCurrency() : "VND")
                                .method("WALLET")
                                .status(TrangThaiThanhToan.PENDING)
                                .transactionCode("TX-" + walletRef)
                                .currentAttemptReference("ATT-" + walletRef)
                                .build();
                        khoGiaoDichThanhToan.save(moi);
                    }
                    return null;
                });
            } catch (DataIntegrityViolationException ignored) {
                // Concurrent creation -> buoc tiep theo se lock va doc lai
            }
        }

        // 2. Tru tien vi & chuyen trang thai trong cung transaction co PESSIMISTIC_WRITE lock
        GiaoDichThanhToan tx = transactionTemplate.execute(status -> {
            GiaoDichThanhToan lockedTx = khoGiaoDichThanhToan.findByBookingIdWithLock(bookingId)
                    .orElseThrow(() -> new LoiNghiepVu(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND",
                            "Không tìm thấy giao dịch thanh toán."));

            if (lockedTx.getCustomerId() != null && !lockedTx.getCustomerId().equals(userId)) {
                throw new LoiNghiepVu(HttpStatus.FORBIDDEN, "FORBIDDEN",
                        "Bạn không có quyền thanh toán đơn đặt sân của người khác.");
            }

            if (lockedTx.getStatus() == TrangThaiThanhToan.SUCCESS) {
                return lockedTx;
            }

            if (lockedTx.getStatus() != TrangThaiThanhToan.PENDING) {
                throw new LoiNghiepVu(HttpStatus.CONFLICT, "PAYMENT_NOT_PENDING",
                        "Giao dịch không ở trạng thái chờ thanh toán (trạng thái hiện tại: " + lockedTx.getStatus() + ").");
            }

            ThongTinVi vi = khoThongTinVi.findByUserIdWithLock(userId)
                    .orElseGet(() -> layHoacTaoVi(userId));

            if (vi.getBalance().compareTo(lockedTx.getAmount()) < 0) {
                throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INSUFFICIENT_BALANCE",
                        String.format("Số dư Ví ESportKing không đủ (Số dư: %,d đ, Cần thanh toán: %,d đ). Vui lòng nạp thêm tiền.",
                                vi.getBalance().longValue(), lockedTx.getAmount().longValue()));
            }

            BigDecimal before = vi.getBalance();
            BigDecimal after = before.subtract(lockedTx.getAmount());
            vi.setBalance(after);
            khoThongTinVi.save(vi);

            GiaoDichVi wTx = GiaoDichVi.builder()
                    .walletId(vi.getId())
                    .userId(userId)
                    .type(LoaiGiaoDichVi.PAYMENT)
                    .amount(lockedTx.getAmount())
                    .balanceBefore(before)
                    .balanceAfter(after)
                    .description("Thanh toán đơn đặt sân #" + bookingId + " bằng Số dư Ví ESportKing")
                    .referenceId("PAY-BOOKING-" + bookingId)
                    .build();
            khoGiaoDichVi.save(wTx);

            lockedTx.setStatus(TrangThaiThanhToan.SUCCESS);
            lockedTx.setMethod("WALLET");
            lockedTx.setCustomerId(userId);
            return khoGiaoDichThanhToan.save(lockedTx);
        });

        if (tx.getStatus() == TrangThaiThanhToan.SUCCESS && "CONFIRMED".equals(tx.getCallbackStatus())) {
            dichVuXuatHoaDonPdf.xuatHoaDonAnToan(tx.getId());
            return TraVeGiaoDichThanhToan.tuThucThe(khoGiaoDichThanhToan.findById(tx.getId()).orElse(tx));
        }

        // 3. Goi xac nhan sang Booking Service ben ngoai DB transaction
        try {
            boolean confirmed = dichVuGoiDatSanNoiBo.xacNhanThanhToan(
                    bookingId, tx.getId(), tx.getCurrentAttemptReference(), Instant.now());

            if (confirmed) {
                transactionTemplate.execute(s -> {
                    khoGiaoDichThanhToan.findById(tx.getId()).ifPresent(cur -> {
                        cur.setCallbackStatus("CONFIRMED");
                        khoGiaoDichThanhToan.save(cur);
                    });
                    return null;
                });
                dichVuXuatHoaDonPdf.xuatHoaDonAnToan(tx.getId());
            } else {
                // Booking Service tam thoi khong phan hoi -> Ghi doi soat de worker xu ly lai
                transactionTemplate.execute(s -> {
                    khoGiaoDichThanhToan.findById(tx.getId()).ifPresent(cur -> {
                        cur.setCallbackStatus("RECONCILIATION_REQUIRED");
                        khoGiaoDichThanhToan.save(cur);
                    });
                    khoDoiSoatThanhToan.save(DoiSoatThanhToan.builder()
                            .paymentId(tx.getId())
                            .status("RECONCILIATION_REQUIRED")
                            .retryCount(3)
                            .lastError("Thanh toan vi thanh cong nhung Booking Service chua phan hoi")
                            .build());
                    return null;
                });
            }
        } catch (LoiNghiepVu conflictEx) {
            // Don dat da het han/huy ngay luc tru vi -> Hoan lai tien vao vi tu dong de khach khong mat tien
            transactionTemplate.execute(s -> {
                khoGiaoDichThanhToan.findByIdWithLock(tx.getId()).ifPresent(cur -> {
                    if (cur.getStatus() == TrangThaiThanhToan.SUCCESS) {
                        cur.setStatus(TrangThaiThanhToan.REJECTED_EXPIRED);
                        cur.setCallbackStatus("AUTO_REFUNDED_EXPIRED");
                        khoGiaoDichThanhToan.save(cur);
                        hoanTienVaoVi(userId, cur.getAmount(), bookingId,
                                "Tự động hoàn tiền do đơn #" + bookingId + " đã hết hạn khi thanh toán ví");
                    }
                });
                return null;
            });
            throw conflictEx;
        }

        GiaoDichThanhToan finalTx = khoGiaoDichThanhToan.findById(tx.getId()).orElse(tx);
        return TraVeGiaoDichThanhToan.tuThucThe(finalTx);
    }

    private void guiThongBaoSauCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
