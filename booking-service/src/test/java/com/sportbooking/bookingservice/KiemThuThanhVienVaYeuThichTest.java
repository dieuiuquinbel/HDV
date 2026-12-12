package com.sportbooking.bookingservice;

import com.sportbooking.bookingservice.dichvu.DichVuThanhVienVaYeuThich;
import com.sportbooking.bookingservice.khodulieu.KhoDonDatSan;
import com.sportbooking.bookingservice.khodulieu.KhoMaUuDai;
import com.sportbooking.bookingservice.khodulieu.KhoSanYeuThich;
import com.sportbooking.bookingservice.khodulieu.KhoVoucherNguoiDung;
import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import com.sportbooking.bookingservice.thucthe.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KiemThuThanhVienVaYeuThichTest {

    private KhoDonDatSan khoDonDatSan;
    private KhoMaUuDai khoMaUuDai;
    private KhoVoucherNguoiDung khoVoucherNguoiDung;
    private KhoSanYeuThich khoSanYeuThich;
    private DichVuThanhVienVaYeuThich service;

    @BeforeEach
    void setUp() {
        khoDonDatSan = mock(KhoDonDatSan.class);
        khoMaUuDai = mock(KhoMaUuDai.class);
        khoVoucherNguoiDung = mock(KhoVoucherNguoiDung.class);
        khoSanYeuThich = mock(KhoSanYeuThich.class);
        service = new DichVuThanhVienVaYeuThich(khoDonDatSan, khoMaUuDai, khoVoucherNguoiDung, khoSanYeuThich);
    }

    @Test
    @DisplayName("Tich 10 diem moi 10.000d tren tat ca don (ke ca don da huy) va doi voucher thanh cong")
    void testTichDiemVaDoiVoucher() {
        DonDatSan don1 = DonDatSan.builder().id(1L).customerId(5L).totalAmount(new BigDecimal("350000")).status(TrangThaiDonDat.CONFIRMED).build();
        DonDatSan don2 = DonDatSan.builder().id(2L).customerId(5L).totalAmount(new BigDecimal("200000")).status(TrangThaiDonDat.CANCELLED_REFUNDED).build();
        when(khoDonDatSan.findByCustomerId(5L)).thenReturn(List.of(don1, don2));

        List<VoucherNguoiDung> stored = new ArrayList<>();
        when(khoVoucherNguoiDung.findByUserIdOrderByCreatedAtDesc(5L)).thenAnswer(inv -> List.copyOf(stored));
        when(khoVoucherNguoiDung.save(any(VoucherNguoiDung.class))).thenAnswer(inv -> {
            VoucherNguoiDung v = inv.getArgument(0);
            v.setId((long) (stored.size() + 1));
            v.setCreatedAt(Instant.now());
            stored.add(0, v);
            return v;
        });

        Map<String, Object> before = service.layKhoVoucherVaDiem(5L);
        assertEquals(550, before.get("achievementPoints"));
        assertEquals(550, before.get("availablePoints"));
        assertEquals("SILVER", before.get("tierId"));

        // Doi DONG20K (200 diem) -> con 350 diem
        Map<String, Object> after = service.doiDiemLayVoucher(5L, "DONG20K");
        assertEquals(550, after.get("achievementPoints"));
        assertEquals(200, after.get("spentPoints"));
        assertEquals(350, after.get("availablePoints"));
        assertTrue(((List<?>) after.get("redeemedCodes")).contains("DONG20K"));

        // Doi VANG70K (700 diem) khi chi con 350 diem -> bi chan
        LoiNghiepVu ex = assertThrows(LoiNghiepVu.class, () -> service.doiDiemLayVoucher(5L, "VANG70K"));
        assertEquals("INSUFFICIENT_POINTS", ex.getCode());
    }

    @Test
    @DisplayName("Chan tu luu ma voucher doi diem ma khong doi bang diem")
    void testChanTuLuuMaDoiDiem() {
        LoiNghiepVu ex = assertThrows(LoiNghiepVu.class, () -> service.luuVoucher(5L, "KIMCUONG100K"));
        assertEquals("REWARD_VOUCHER_REQUIRES_REDEEM", ex.getCode());
    }

    @Test
    @DisplayName("Toggle san yeu thich them va xoa dong bo trong DB")
    void testToggleSanYeuThich() {
        SanYeuThichNguoiDung savedEntity = SanYeuThichNguoiDung.builder().id(1L).userId(5L).courtCode("BD-CS1-01").build();
        when(khoSanYeuThich.findByUserIdAndCourtCodeIgnoreCase(5L, "BD-CS1-01"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(savedEntity));
        when(khoSanYeuThich.findByUserIdOrderByCreatedAtDesc(5L))
                .thenReturn(List.of(savedEntity))
                .thenReturn(List.of());

        Map<String, Object> first = service.toggleSanYeuThich(5L, "bd-cs1-01");
        assertEquals(true, first.get("added"));
        assertEquals(List.of("BD-CS1-01"), first.get("favorites"));

        Map<String, Object> second = service.toggleSanYeuThich(5L, "BD-CS1-01");
        assertEquals(false, second.get("added"));
        assertEquals(List.of(), second.get("favorites"));
        verify(khoSanYeuThich).delete(savedEntity);
    }
}
