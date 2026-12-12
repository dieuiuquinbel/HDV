package com.sportbooking.bookingservice;

import com.sportbooking.bookingservice.dichvu.DichVuDatSan;
import com.sportbooking.bookingservice.dichvu.DichVuGoiSanNoiBo;
import com.sportbooking.bookingservice.dichvu.DichVuGoiThanhToanNoiBo;
import com.sportbooking.bookingservice.dichvu.DichVuGoiThongBaoNoiBo;
import com.sportbooking.bookingservice.dichvu.TacVuKiemTraHetHan;
import com.sportbooking.bookingservice.dulieu.TraVeCauHinhSanNoiBo;
import com.sportbooking.bookingservice.dulieu.YeuCauXacNhanThanhToan;
import com.sportbooking.bookingservice.khodulieu.KhoDonDatSan;
import com.sportbooking.bookingservice.khodulieu.KhoKhoaKhungGio;
import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import com.sportbooking.bookingservice.thucthe.DonDatSan;
import com.sportbooking.bookingservice.thucthe.TrangThaiDonDat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.*;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
public class KiemThuXacNhanVaHoanTienTest {

    private static final ZoneId ZONE_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    private DichVuDatSan dichVuDatSan;

    @Autowired
    private TacVuKiemTraHetHan tacVuKiemTraHetHan;

    @Autowired
    private KhoDonDatSan khoDonDatSan;

    @Autowired
    private KhoKhoaKhungGio khoKhoaKhungGio;

    @MockBean
    private DichVuGoiSanNoiBo dichVuGoiSanNoiBo;

    @MockBean
    private DichVuGoiThanhToanNoiBo dichVuGoiThanhToanNoiBo;

    @MockBean
    private DichVuGoiThongBaoNoiBo dichVuGoiThongBaoNoiBo;

    @BeforeEach
    void setUp() {
        khoKhoaKhungGio.deleteAll();
        khoDonDatSan.deleteAll();
        reset(dichVuGoiSanNoiBo, dichVuGoiThanhToanNoiBo, dichVuGoiThongBaoNoiBo);

        TraVeCauHinhSanNoiBo mockConfig = new TraVeCauHinhSanNoiBo();
        mockConfig.setCourtId(1L);
        mockConfig.setCourtName("San Cau Long VIP 1");
        mockConfig.setCourtStatus("ACTIVE");
        mockConfig.setVenueId(1L);
        mockConfig.setVenueName("Cum San Cau Long So 1");
        mockConfig.setOwnerId(888L);
        mockConfig.setVenueStatus("ACTIVE");
        mockConfig.setBasePrice(new BigDecimal("100000.00"));
        mockConfig.setCurrency("VND");
        mockConfig.setMinDurationMinutes(60);
        mockConfig.setMaxDurationMinutes(720);
        mockConfig.setOpenTime(LocalTime.of(6, 0));
        mockConfig.setCloseTime(LocalTime.of(22, 0));
        mockConfig.setPriceRules(Collections.emptyList());

        when(dichVuGoiSanNoiBo.layCauHinhSan(eq(1L), any(LocalDate.class))).thenReturn(mockConfig);
    }

    @Test
    @DisplayName("Xac nhan thanh toan lan 2 cho don da CONFIRMED phai thanh cong (idempotent) va khong gui trung thong bao")
    void testXacNhanThanhToanLanHaiIdempotent() {
        DonDatSan booking = khoDonDatSan.save(DonDatSan.builder()
                .customerId(101L)
                .courtId(1L)
                .bookingDate(LocalDate.now(ZONE_VN).plusDays(2))
                .startSlot(LocalTime.of(9, 0))
                .endSlot(LocalTime.of(11, 0))
                .totalAmount(new BigDecimal("200000.00"))
                .currency("VND")
                .status(TrangThaiDonDat.PENDING_PAYMENT)
                .expiredAt(Instant.now().plus(Duration.ofMinutes(10)))
                .build());

        YeuCauXacNhanThanhToan req = new YeuCauXacNhanThanhToan();
        req.setPaymentId(55L);
        req.setAttemptReference("ATT-1");
        req.setPaidAt(Instant.now());

        // Lan 1: PENDING_PAYMENT -> CONFIRMED, gui thong bao/email 1 lan
        assertDoesNotThrow(() -> dichVuDatSan.xacNhanThanhToanNoiBo(booking.getId(), req));
        assertEquals(TrangThaiDonDat.CONFIRMED, khoDonDatSan.findById(booking.getId()).orElseThrow().getStatus());
        verify(dichVuGoiThongBaoNoiBo, times(1)).guiThongBaoKemEmail(
                eq(101L), anyString(), anyString(), eq("PAYMENT_SUCCESS"), eq(booking.getId()),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString());

        // Lan 2 (retry): da CONFIRMED -> van thanh cong, khong nem 409, khong gui lai thong bao
        assertDoesNotThrow(() -> dichVuDatSan.xacNhanThanhToanNoiBo(booking.getId(), req));
        assertEquals(TrangThaiDonDat.CONFIRMED, khoDonDatSan.findById(booking.getId()).orElseThrow().getStatus());
        verify(dichVuGoiThongBaoNoiBo, times(1)).guiThongBaoKemEmail(
                eq(101L), anyString(), anyString(), eq("PAYMENT_SUCCESS"), eq(booking.getId()),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Xac nhan thanh toan cho don da CANCELLED van phai tra 409 BOOKING_NOT_PAYABLE")
    void testXacNhanThanhToanDonDaHuyVanBao409() {
        DonDatSan booking = khoDonDatSan.save(DonDatSan.builder()
                .customerId(102L)
                .courtId(1L)
                .bookingDate(LocalDate.now(ZONE_VN).plusDays(2))
                .startSlot(LocalTime.of(10, 0))
                .endSlot(LocalTime.of(11, 0))
                .totalAmount(new BigDecimal("100000.00"))
                .currency("VND")
                .status(TrangThaiDonDat.CANCELLED)
                .expiredAt(Instant.now().plus(Duration.ofMinutes(10)))
                .build());

        YeuCauXacNhanThanhToan req = new YeuCauXacNhanThanhToan();
        req.setPaymentId(56L);
        req.setAttemptReference("ATT-2");
        req.setPaidAt(Instant.now());

        LoiNghiepVu ex = assertThrows(LoiNghiepVu.class, () -> dichVuDatSan.xacNhanThanhToanNoiBo(booking.getId(), req));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("BOOKING_NOT_PAYABLE", ex.getCode());
    }

    @Test
    @DisplayName("Thu lai hoan tien cho don huy duoi 5h (50%) phai gui dung 100.000d thay vi 200.000d")
    void testThuLaiHoanTien50PhanTramKhongHoanDu() {
        ZonedDateTime startZdt = ZonedDateTime.now(ZONE_VN).plusHours(2).withSecond(0).withNano(0);
        DonDatSan booking = khoDonDatSan.save(DonDatSan.builder()
                .customerId(201L)
                .courtId(1L)
                .bookingDate(startZdt.toLocalDate())
                .startSlot(startZdt.toLocalTime())
                .endSlot(startZdt.toLocalTime().plusHours(1))
                .totalAmount(new BigDecimal("200000.00"))
                .currency("VND")
                .status(TrangThaiDonDat.CONFIRMED)
                .expiredAt(Instant.now().plus(Duration.ofMinutes(10)))
                .build());

        // Lan 1 luc huy: Payment tam loi mang (tra false) -> don giu REFUND_PENDING
        when(dichVuGoiThanhToanNoiBo.yeuCauHoanTien(eq(booking.getId()), any(BigDecimal.class), anyString()))
                .thenReturn(false)
                .thenReturn(true);

        dichVuDatSan.huyDonDat(booking.getId(), 201L, "CUSTOMER");

        DonDatSan sauKhiHuy = khoDonDatSan.findById(booking.getId()).orElseThrow();
        assertEquals(TrangThaiDonDat.REFUND_PENDING, sauKhiHuy.getStatus());
        assertEquals(0, new BigDecimal("100000").compareTo(sauKhiHuy.getRefundAmount()));
        assertNotNull(sauKhiHuy.getRefundReason());
        assertTrue(sauKhiHuy.getRefundReason().contains("50%"));

        // Lan 2: Worker doi soat chay lai -> phai gui dung 100.000d va chuyen CANCELLED_REFUNDED
        tacVuKiemTraHetHan.xuLyHoanTienChoDoiSoat();

        DonDatSan sauDoiSoat = khoDonDatSan.findById(booking.getId()).orElseThrow();
        assertEquals(TrangThaiDonDat.CANCELLED_REFUNDED, sauDoiSoat.getStatus());

        verify(dichVuGoiThanhToanNoiBo, times(2)).yeuCauHoanTien(
                eq(booking.getId()),
                argThat(amount -> amount != null && amount.compareTo(new BigDecimal("100000")) == 0),
                contains("50%"));
    }

    @Test
    @DisplayName("Thu lai hoan tien cho don huy tu 5h den duoi 12h (80%) phai gui dung 160.000d thay vi 200.000d")
    void testThuLaiHoanTien80PhanTramKhongHoanDu() {
        ZonedDateTime startZdt = ZonedDateTime.now(ZONE_VN).plusHours(8).withSecond(0).withNano(0);
        DonDatSan booking = khoDonDatSan.save(DonDatSan.builder()
                .customerId(202L)
                .courtId(1L)
                .bookingDate(startZdt.toLocalDate())
                .startSlot(startZdt.toLocalTime())
                .endSlot(startZdt.toLocalTime().plusHours(1))
                .totalAmount(new BigDecimal("200000.00"))
                .currency("VND")
                .status(TrangThaiDonDat.CONFIRMED)
                .expiredAt(Instant.now().plus(Duration.ofMinutes(10)))
                .build());

        when(dichVuGoiThanhToanNoiBo.yeuCauHoanTien(eq(booking.getId()), any(BigDecimal.class), anyString()))
                .thenReturn(false)
                .thenReturn(true);

        dichVuDatSan.huyDonDat(booking.getId(), 202L, "CUSTOMER");

        DonDatSan sauKhiHuy = khoDonDatSan.findById(booking.getId()).orElseThrow();
        assertEquals(TrangThaiDonDat.REFUND_PENDING, sauKhiHuy.getStatus());
        assertEquals(0, new BigDecimal("160000").compareTo(sauKhiHuy.getRefundAmount()));

        tacVuKiemTraHetHan.xuLyHoanTienChoDoiSoat();

        DonDatSan sauDoiSoat = khoDonDatSan.findById(booking.getId()).orElseThrow();
        assertEquals(TrangThaiDonDat.CANCELLED_REFUNDED, sauDoiSoat.getStatus());

        verify(dichVuGoiThanhToanNoiBo, times(2)).yeuCauHoanTien(
                eq(booking.getId()),
                argThat(amount -> amount != null && amount.compareTo(new BigDecimal("160000")) == 0),
                contains("80%"));
    }

    @Test
    @DisplayName("Don REFUND_PENDING thieu refundAmount bi bo qua an toan, khong tu y gui totalAmount")
    void testBoQuaDonThieuRefundAmountDeKhongHoanDu() {
        DonDatSan legacyBooking = khoDonDatSan.save(DonDatSan.builder()
                .customerId(203L)
                .courtId(1L)
                .bookingDate(LocalDate.now(ZONE_VN).plusDays(1))
                .startSlot(LocalTime.of(15, 0))
                .endSlot(LocalTime.of(16, 0))
                .totalAmount(new BigDecimal("200000.00"))
                .currency("VND")
                .status(TrangThaiDonDat.REFUND_PENDING)
                .expiredAt(Instant.now().plus(Duration.ofMinutes(10)))
                .build());

        tacVuKiemTraHetHan.xuLyHoanTienChoDoiSoat();

        verify(dichVuGoiThanhToanNoiBo, never()).yeuCauHoanTien(eq(legacyBooking.getId()), any(), any());
        assertEquals(TrangThaiDonDat.REFUND_PENDING, khoDonDatSan.findById(legacyBooking.getId()).orElseThrow().getStatus());
    }
}
