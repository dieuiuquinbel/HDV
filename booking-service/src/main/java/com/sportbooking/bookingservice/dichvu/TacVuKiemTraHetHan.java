/**
 * File: TacVuKiemTraHetHan.java
 * Muc dich: Tac vu chay ngam dinh ky (@Scheduled) xu ly het han, hoan tat, nhac lich 5h va doi soat hoan tien REFUND_PENDING.
 * Chuc nang: Dung transaction doc lap cho tung don voi PESSIMISTIC_WRITE lock, khong giu DB lock khi goi HTTP ra ngoai.
 */
package com.sportbooking.bookingservice.dichvu;

import com.sportbooking.bookingservice.baomat.CheckinSecurityUtil;
import com.sportbooking.bookingservice.dulieu.TraVeCauHinhSanNoiBo;
import com.sportbooking.bookingservice.khodulieu.KhoDonDatSan;
import com.sportbooking.bookingservice.khodulieu.KhoKhoaKhungGio;
import com.sportbooking.bookingservice.thucthe.DonDatSan;
import com.sportbooking.bookingservice.thucthe.TrangThaiDonDat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
@Slf4j
public class TacVuKiemTraHetHan {

    private final KhoDonDatSan khoDonDatSan;
    private final KhoKhoaKhungGio khoKhoaKhungGio;
    private final DichVuGoiThanhToanNoiBo dichVuGoiThanhToanNoiBo;
    private final DichVuGoiThongBaoNoiBo dichVuGoiThongBaoNoiBo;
    private final DichVuGoiSanNoiBo dichVuGoiSanNoiBo;
    private final TransactionTemplate transactionTemplate;

    private static final ZoneId ZONE_VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MAX_REMINDER_CACHE = 5000;
    private final Set<Long> daNhacLich5h = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelay = 15000)
    public void xuLyDonHetHanVaHoanTat() {
        Instant now = Instant.now();

        // 1. Quet cac don PENDING_PAYMENT da qua expiredAt (10 phut) - lock tung don doc lap
        List<DonDatSan> expiredList = khoDonDatSan.findByStatusAndExpiredAtLessThan(TrangThaiDonDat.PENDING_PAYMENT, now);
        for (DonDatSan candidate : expiredList) {
            Boolean expired = transactionTemplate.execute(s -> {
                DonDatSan locked = khoDonDatSan.findByIdWithLock(candidate.getId()).orElse(null);
                if (locked != null && locked.getStatus() == TrangThaiDonDat.PENDING_PAYMENT
                        && locked.getExpiredAt() != null && locked.getExpiredAt().isBefore(Instant.now())) {
                    locked.setStatus(TrangThaiDonDat.EXPIRED);
                    khoDonDatSan.save(locked);
                    khoKhoaKhungGio.deleteByBookingId(locked.getId());
                    return true;
                }
                return false;
            });
            if (Boolean.TRUE.equals(expired)) {
                log.info("Don dat {} da het han thanh toan -> EXPIRED va giai phong lock.", candidate.getId());
                dichVuGoiThanhToanNoiBo.tuChoiThanhToan(candidate.getId(), "EXPIRED");
            }
        }

        // 2. Quet cac don CONFIRMED / CHECKED_IN da ket thuc gio choi -> COMPLETED
        LocalDate today = LocalDate.now(ZONE_VN);
        List<DonDatSan> activeList = new ArrayList<>();
        activeList.addAll(khoDonDatSan.findByStatusAndBookingDateLessThanEqual(TrangThaiDonDat.CONFIRMED, today));
        activeList.addAll(khoDonDatSan.findByStatusAndBookingDateLessThanEqual(TrangThaiDonDat.CHECKED_IN, today));
        for (DonDatSan candidate : activeList) {
            LocalDateTime endDt = LocalDateTime.of(candidate.getBookingDate(), candidate.getEndSlot());
            if (!endDt.atZone(ZONE_VN).toInstant().isBefore(now)) {
                continue;
            }
            Boolean completed = transactionTemplate.execute(s -> {
                DonDatSan locked = khoDonDatSan.findByIdWithLock(candidate.getId()).orElse(null);
                if (locked != null && (locked.getStatus() == TrangThaiDonDat.CONFIRMED
                        || locked.getStatus() == TrangThaiDonDat.CHECKED_IN)) {
                    locked.setStatus(TrangThaiDonDat.COMPLETED);
                    khoDonDatSan.save(locked);
                    khoKhoaKhungGio.deleteByBookingId(locked.getId());
                    return true;
                }
                return false;
            });
            if (Boolean.TRUE.equals(completed)) {
                daNhacLich5h.remove(candidate.getId());
                try {
                    dichVuGoiThongBaoNoiBo.guiThongBao(
                            candidate.getCustomerId(),
                            "Hoàn tất ca thi đấu đơn đặt #" + candidate.getId(),
                            "Ca thi đấu ngày " + candidate.getBookingDate() + " (" + candidate.getStartSlot() + " - " + candidate.getEndSlot() + ") của bạn đã hoàn tất. Cảm ơn bạn đã sử dụng dịch vụ tại ESportKing!",
                            "BOOKING_COMPLETED",
                            candidate.getId());
                } catch (Exception ex) {
                    log.warn("Khong the gui thong bao hoan tat cho bookingId={}: {}", candidate.getId(), ex.getMessage());
                }
            }
        }

        // 3. Nhac lich truoc 5 tieng (notification-service cung chong trung bang event_id unique)
        if (daNhacLich5h.size() > MAX_REMINDER_CACHE) {
            daNhacLich5h.clear();
        }
        List<DonDatSan> upcomingConfirmed = khoDonDatSan.findByStatusAndBookingDateLessThanEqual(
                TrangThaiDonDat.CONFIRMED, today.plusDays(1));
        for (DonDatSan booking : upcomingConfirmed) {
            if (daNhacLich5h.contains(booking.getId())) continue;

            LocalDateTime startDt = LocalDateTime.of(booking.getBookingDate(), booking.getStartSlot());
            Instant startInstant = startDt.atZone(ZONE_VN).toInstant();
            long minutesUntilStart = Duration.between(now, startInstant).toMinutes();

            if (minutesUntilStart > 0 && minutesUntilStart <= 300) {
                guiNhacLichTruoc5Tieng(booking, minutesUntilStart);
                daNhacLich5h.add(booking.getId());
            }
        }
    }

    /**
     * Worker doi soat Saga: tu dong goi lai hoan tien cho cac don bi mac o REFUND_PENDING khi payment-service tam loi mang.
     */
    @Scheduled(fixedDelay = 30000)
    public void xuLyHoanTienChoDoiSoat() {
        List<DonDatSan> pendingRefunds = khoDonDatSan.findTop20ByStatusOrderByUpdatedAtAsc(TrangThaiDonDat.REFUND_PENDING);
        if (pendingRefunds.isEmpty()) {
            return;
        }
        for (DonDatSan booking : pendingRefunds) {
            try {
                BigDecimal soTienHoan = booking.getRefundAmount();
                if (soTienHoan == null) {
                    log.error("[SAGA RECONCILE] Don #{} dang o REFUND_PENDING nhung thieu refundAmount; bo qua de tranh hoan du.", booking.getId());
                    continue;
                }
                String lyDoHoan = (booking.getRefundReason() != null && !booking.getRefundReason().isBlank())
                        ? booking.getRefundReason()
                        : ("Doi soat hoan tien tu dong don #" + booking.getId());
                boolean ok = dichVuGoiThanhToanNoiBo.yeuCauHoanTien(
                        booking.getId(), soTienHoan, lyDoHoan);
                if (ok) {
                    Boolean updated = transactionTemplate.execute(s -> {
                        DonDatSan locked = khoDonDatSan.findByIdWithLock(booking.getId()).orElse(null);
                        if (locked != null && locked.getStatus() == TrangThaiDonDat.REFUND_PENDING) {
                            locked.setStatus(TrangThaiDonDat.CANCELLED_REFUNDED);
                            khoDonDatSan.save(locked);
                            return true;
                        }
                        return false;
                    });
                    if (Boolean.TRUE.equals(updated)) {
                        dichVuGoiThongBaoNoiBo.guiThongBao(
                                booking.getCustomerId(),
                                "Hoàn tiền đơn đặt sân #" + booking.getId() + " thành công",
                                String.format("Hệ thống đã hoàn tất đối soát và cộng %,d đ tiền hoàn đơn #%d vào Ví SportPay của bạn.",
                                        soTienHoan.longValue(), booking.getId()),
                                "BOOKING_REFUNDED",
                                booking.getId());
                        log.info("[SAGA RECONCILE] Da hoan tat hoan tien {} cho don #{}", soTienHoan, booking.getId());
                    }
                }
            } catch (Exception ex) {
                log.warn("[SAGA RECONCILE] Chua the doi soat hoan tien don #{}: {}", booking.getId(), ex.getMessage());
            }
        }
    }

    private void guiNhacLichTruoc5Tieng(DonDatSan booking, long minutesUntilStart) {
        try {
            TraVeCauHinhSanNoiBo config = null;
            try {
                config = dichVuGoiSanNoiBo.layCauHinhSan(booking.getCourtId(), booking.getBookingDate());
            } catch (Exception ignored) {}

            Long venueId = (config != null && config.getVenueId() != null) ? config.getVenueId() : 1L;
            String tenCoSo = com.sportbooking.bookingservice.cauhinh.ThongTinCoSoUtil.tenCoSo(venueId);
            String diaChi = com.sportbooking.bookingservice.cauhinh.ThongTinCoSoUtil.diaChiCoSo(venueId);
            String mapsUrl = com.sportbooking.bookingservice.cauhinh.ThongTinCoSoUtil.googleMapsUrl(venueId);
            String tenSan = (config != null && config.getCourtName() != null) ? config.getCourtName() : ("Sân #" + booking.getCourtId());
            String khungGio = booking.getBookingDate() + " • " + booking.getStartSlot() + " - " + booking.getEndSlot();
            String checkinToken = CheckinSecurityUtil.taoMaCheckin(booking.getId(), booking.getCustomerId(), booking.getBookingDate());

            long gioConLai = Math.max(1, (minutesUntilStart + 59) / 60);
            String title = "Nhắc lịch thi đấu đơn #" + booking.getId() + " (còn ~" + gioConLai + " giờ)";
            String msg = "Bạn có lịch thi đấu tại " + tenSan + " (" + tenCoSo + ") vào " + khungGio
                    + ". Vui lòng đến sớm 10 phút và xuất trình mã QR Check-in tại quầy trực ban.";

            dichVuGoiThongBaoNoiBo.guiThongBaoKemEmail(
                    booking.getCustomerId(),
                    title,
                    msg,
                    "BOOKING_REMINDER_5H",
                    booking.getId(),
                    checkinToken,
                    tenSan,
                    khungGio,
                    tenCoSo,
                    diaChi,
                    mapsUrl);
            log.info("[REMINDER 5H] Da gui nhac lich cho don #{} (con {} phut)", booking.getId(), minutesUntilStart);
        } catch (Exception ex) {
            log.warn("[REMINDER 5H] Loi gui nhac lich cho don #{}: {}", booking.getId(), ex.getMessage());
        }
    }
}
