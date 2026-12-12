package com.sportbooking.paymentservice.tacvu;

import com.sportbooking.paymentservice.dichvu.DichVuGoiDatSanNoiBo;
import com.sportbooking.paymentservice.hoadon.DichVuXuatHoaDonPdf;
import com.sportbooking.paymentservice.khodulieu.KhoDoiSoatThanhToan;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichThanhToan;
import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import com.sportbooking.paymentservice.thucthe.DoiSoatThanhToan;
import com.sportbooking.paymentservice.thucthe.GiaoDichThanhToan;
import com.sportbooking.paymentservice.thucthe.TrangThaiThanhToan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

/**
 * Worker tu dong doi soat lai cac giao dich bi loi mang khi callback sang Booking Service.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TacVuDoiSoatThanhToan {

    private static final int MAX_RETRIES = 10;

    private final KhoDoiSoatThanhToan khoDoiSoatThanhToan;
    private final KhoGiaoDichThanhToan khoGiaoDichThanhToan;
    private final DichVuGoiDatSanNoiBo dichVuGoiDatSanNoiBo;
    private final DichVuXuatHoaDonPdf dichVuXuatHoaDonPdf;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelay = 30000)
    public void xuLyDoiSoatThanhToan() {
        List<DoiSoatThanhToan> danhSach = khoDoiSoatThanhToan.findTop20ByStatusOrderByIdAsc("RECONCILIATION_REQUIRED");
        if (danhSach.isEmpty()) {
            return;
        }

        for (DoiSoatThanhToan ds : danhSach) {
            try {
                GiaoDichThanhToan tx = khoGiaoDichThanhToan.findById(ds.getPaymentId()).orElse(null);
                if (tx == null || tx.getStatus() != TrangThaiThanhToan.SUCCESS) {
                    capNhatTrangThaiDoiSoat(ds.getId(), "SKIPPED", "Giao dich khong con o trang thai SUCCESS");
                    continue;
                }

                boolean ok = dichVuGoiDatSanNoiBo.xacNhanThanhToan(
                        tx.getBookingId(), tx.getId(), tx.getCurrentAttemptReference(), Instant.now());

                if (ok) {
                    transactionTemplate.execute(s -> {
                        khoGiaoDichThanhToan.findById(tx.getId()).ifPresent(cur -> {
                            cur.setCallbackStatus("CONFIRMED");
                            khoGiaoDichThanhToan.save(cur);
                        });
                        khoDoiSoatThanhToan.findById(ds.getId()).ifPresent(rec -> {
                            rec.setStatus("RESOLVED");
                            rec.setLastError(null);
                            khoDoiSoatThanhToan.save(rec);
                        });
                        return null;
                    });
                    dichVuXuatHoaDonPdf.xuatHoaDonAnToan(tx.getId());
                    log.info("Doi soat thanh cong paymentId={} cho bookingId={}", tx.getId(), tx.getBookingId());
                } else {
                    tangSoLanThu(ds.getId(), "Booking Service van chua phan hoi khi doi soat");
                }
            } catch (LoiNghiepVu conflictEx) {
                capNhatTrangThaiDoiSoat(ds.getId(), "MANUAL_REVIEW_REQUIRED",
                        "Booking xung dot khi doi soat: " + conflictEx.getMessage());
            } catch (Exception ex) {
                tangSoLanThu(ds.getId(), ex.getMessage());
            }
        }
    }

    private void capNhatTrangThaiDoiSoat(Long id, String status, String err) {
        transactionTemplate.execute(s -> {
            khoDoiSoatThanhToan.findById(id).ifPresent(rec -> {
                rec.setStatus(status);
                rec.setLastError(err);
                khoDoiSoatThanhToan.save(rec);
            });
            return null;
        });
    }

    private void tangSoLanThu(Long id, String err) {
        transactionTemplate.execute(s -> {
            khoDoiSoatThanhToan.findById(id).ifPresent(rec -> {
                int next = (rec.getRetryCount() != null ? rec.getRetryCount() : 0) + 1;
                rec.setRetryCount(next);
                rec.setLastError(err);
                if (next >= MAX_RETRIES) {
                    rec.setStatus("MANUAL_REVIEW_REQUIRED");
                }
                khoDoiSoatThanhToan.save(rec);
            });
            return null;
        });
    }
}
