package com.sportbooking.notificationservice;

import com.sportbooking.notificationservice.dichvu.DichVuGuiEmail;
import com.sportbooking.notificationservice.dichvu.DichVuThongBao;
import com.sportbooking.notificationservice.dulieu.TraVeThongBao;
import com.sportbooking.notificationservice.dulieu.YeuCauTaoThongBao;
import com.sportbooking.notificationservice.khodulieu.KhoThongBao;
import com.sportbooking.notificationservice.thucthe.ThongBao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KiemThuThongBaoTest {

    private KhoThongBao khoThongBao;
    private DichVuGuiEmail dichVuGuiEmail;
    private DichVuThongBao dichVuThongBao;

    @BeforeEach
    void setUp() {
        khoThongBao = mock(KhoThongBao.class);
        dichVuGuiEmail = mock(DichVuGuiEmail.class);
        dichVuThongBao = new DichVuThongBao(khoThongBao, dichVuGuiEmail);
    }

    @Test
    @DisplayName("Bo qua tao trung khi eventId da ton tai (Idempotent)")
    void testBoQuaKhiTrungEventId() {
        YeuCauTaoThongBao req = new YeuCauTaoThongBao();
        req.setUserId(5L);
        req.setEventId("EVT-BOOKING-1");
        req.setTitle("Test");
        req.setMessage("Noi dung");
        req.setType("BOOKING_CONFIRMED");

        when(khoThongBao.existsByEventId("EVT-BOOKING-1")).thenReturn(true);

        TraVeThongBao res = dichVuThongBao.taoThongBao(req);
        assertNull(res);
        verify(khoThongBao, never()).saveAndFlush(any());
        verify(dichVuGuiEmail, never()).guiEmailThongBaoAsync(any());
    }

    @Test
    @DisplayName("Xu ly an toan khi trung eventId dong thoi (DataIntegrityViolationException)")
    void testBatLoiTrungLapDongThoi() {
        YeuCauTaoThongBao req = new YeuCauTaoThongBao();
        req.setUserId(5L);
        req.setEventId("EVT-RACE-1");
        req.setTitle("Test");
        req.setMessage("Noi dung");
        req.setType("BOOKING_CONFIRMED");

        when(khoThongBao.existsByEventId("EVT-RACE-1")).thenReturn(false);
        when(khoThongBao.saveAndFlush(any(ThongBao.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        TraVeThongBao res = dichVuThongBao.taoThongBao(req);
        assertNull(res);
        verify(dichVuGuiEmail, never()).guiEmailThongBaoAsync(any());
    }

    @Test
    @DisplayName("Luu thong bao moi thanh cong va kich hoat gui email bat dong bo")
    void testTaoThongBaoMoiThanhCong() {
        YeuCauTaoThongBao req = new YeuCauTaoThongBao();
        req.setUserId(5L);
        req.setEventId("EVT-OK-1");
        req.setTitle("Thanh toan thanh cong");
        req.setMessage("Don #1 da xac nhan");
        req.setType("PAYMENT_SUCCESS");

        when(khoThongBao.existsByEventId("EVT-OK-1")).thenReturn(false);
        when(khoThongBao.saveAndFlush(any(ThongBao.class))).thenAnswer(inv -> {
            ThongBao tb = inv.getArgument(0);
            tb.setId(100L);
            return tb;
        });

        TraVeThongBao res = dichVuThongBao.taoThongBao(req);
        assertNotNull(res);
        assertEquals(100L, res.getId());
        verify(dichVuGuiEmail, times(1)).guiEmailThongBaoAsync(req);
    }
}
