package com.sportbooking.paymentservice;

import com.sportbooking.paymentservice.dichvu.DichVuGoiDatSanNoiBo;
import com.sportbooking.paymentservice.dichvu.DichVuGoiThongBaoNoiBo;
import com.sportbooking.paymentservice.dichvu.DichVuVi;
import com.sportbooking.paymentservice.hoadon.DichVuXuatHoaDonPdf;
import com.sportbooking.paymentservice.hoadon.LuuTruHoaDonLocal;
import com.sportbooking.paymentservice.khodulieu.KhoDoiSoatThanhToan;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichThanhToan;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichVi;
import com.sportbooking.paymentservice.khodulieu.KhoThongTinVi;
import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import com.sportbooking.paymentservice.thucthe.GiaoDichThanhToan;
import com.sportbooking.paymentservice.thucthe.GiaoDichVi;
import com.sportbooking.paymentservice.thucthe.ThongTinVi;
import com.sportbooking.paymentservice.thucthe.TrangThaiThanhToan;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class KiemThuViVaHoaDonPdfTest {

    @TempDir
    Path tempInvoiceDir;

    private KhoThongTinVi khoThongTinVi;
    private KhoGiaoDichVi khoGiaoDichVi;
    private KhoGiaoDichThanhToan khoGiaoDichThanhToan;
    private LuuTruHoaDonLocal luuTruHoaDonLocal;
    private DichVuXuatHoaDonPdf dichVuXuatHoaDonPdf;
    private DichVuVi dichVuVi;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        khoThongTinVi = mock(KhoThongTinVi.class);
        khoGiaoDichVi = mock(KhoGiaoDichVi.class);
        khoGiaoDichThanhToan = mock(KhoGiaoDichThanhToan.class);
        KhoDoiSoatThanhToan khoDoiSoat = mock(KhoDoiSoatThanhToan.class);
        DichVuGoiDatSanNoiBo bookingClient = mock(DichVuGoiDatSanNoiBo.class);
        DichVuGoiThongBaoNoiBo notifClient = mock(DichVuGoiThongBaoNoiBo.class);

        TransactionTemplate txTemplate = mock(TransactionTemplate.class);
        when(txTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });

        luuTruHoaDonLocal = new LuuTruHoaDonLocal(tempInvoiceDir.toString());
        dichVuXuatHoaDonPdf = new DichVuXuatHoaDonPdf(luuTruHoaDonLocal, khoGiaoDichThanhToan, txTemplate);
        dichVuVi = new DichVuVi(
                khoThongTinVi, khoGiaoDichVi, khoGiaoDichThanhToan, khoDoiSoat,
                bookingClient, notifClient, dichVuXuatHoaDonPdf, txTemplate
        );
    }

    @Test
    @DisplayName("Khoi tao vi moi voi so du chuan 0 VND va khong tao giao dich qua tang")
    void testKhoiTaoViSoDuKhong() {
        ThongTinVi viMoi = ThongTinVi.builder().id(1L).userId(99L).balance(BigDecimal.ZERO).status("ACTIVE").build();
        when(khoThongTinVi.findByUserId(99L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(viMoi));
        when(khoThongTinVi.insertIgnoreWallet(99L, BigDecimal.ZERO)).thenReturn(1);

        ThongTinVi res = dichVuVi.layHoacTaoVi(99L);

        assertEquals(0, BigDecimal.ZERO.compareTo(res.getBalance()));
        verify(khoThongTinVi).insertIgnoreWallet(eq(99L), eq(BigDecimal.ZERO));
        verify(khoGiaoDichVi, never()).save(any(GiaoDichVi.class));
    }

    @Test
    @DisplayName("Tu choi nap vi khi vuot han muc demo > 5.000.000 VND hoac demo-mode=false")
    void testGioiHanNapViVaDemoMode() {
        ReflectionTestUtils.setField(dichVuVi, "demoMode", true);
        LoiNghiepVu exMax = assertThrows(LoiNghiepVu.class, () ->
                dichVuVi.napTien(10L, new BigDecimal("6000000"), "VietQR", "idem-1"));
        assertEquals("TOPUP_LIMIT_EXCEEDED", exMax.getCode());

        ReflectionTestUtils.setField(dichVuVi, "demoMode", false);
        LoiNghiepVu exDisabled = assertThrows(LoiNghiepVu.class, () ->
                dichVuVi.napTien(10L, new BigDecimal("100000"), "VietQR", "idem-2"));
        assertEquals(HttpStatus.FORBIDDEN, exDisabled.getStatus());
        assertEquals("DEMO_MODE_DISABLED", exDisabled.getCode());
    }

    @Test
    @DisplayName("Mac dinh khong cho tu nap/rut tien ao, khong ghi giao dich")
    void testMacDinhTatTienDemo() {
        LoiNghiepVu topup = assertThrows(LoiNghiepVu.class, () ->
                dichVuVi.napTien(10L, new BigDecimal("1000000"), "VietQR", "idem-default"));
        assertEquals("DEMO_MODE_DISABLED", topup.getCode());
        LoiNghiepVu withdraw = assertThrows(LoiNghiepVu.class, () -> dichVuVi.rutTien(10L, null));
        assertEquals("DEMO_MODE_DISABLED", withdraw.getCode());
        verifyNoInteractions(khoThongTinVi, khoGiaoDichVi);
    }

    @Test
    @DisplayName("Doc lai vi khong tang tien hoac tu ghi giao dich")
    void testDocViKhongTuCongTien() {
        ThongTinVi vi = ThongTinVi.builder().id(1L).userId(10L).balance(new BigDecimal("376000")).build();
        when(khoThongTinVi.findByUserId(10L)).thenReturn(Optional.of(vi));
        assertEquals(new BigDecimal("376000"), dichVuVi.layChiTietVi(10L).getBalance());
        assertEquals(new BigDecimal("376000"), dichVuVi.layChiTietVi(10L).getBalance());
        verify(khoThongTinVi, never()).insertIgnoreWallet(any(), any());
        verify(khoThongTinVi, never()).save(any());
        verify(khoGiaoDichVi, never()).save(any());
    }

    @Test
    @DisplayName("Chong Path Traversal khi luu hoac doc hoa don local")
    void testChongPathTraversal() {
        LoiNghiepVu ex = assertThrows(LoiNghiepVu.class, () ->
                luuTruHoaDonLocal.luuFile("../hack.pdf", "test".getBytes(StandardCharsets.UTF_8)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    @DisplayName("Xuat hoa don PDF tieng Viet vao thu muc local va chan IDOR khi tai")
    void testXuatVaTaiHoaDonPdf() throws Exception {
        GiaoDichThanhToan tx = GiaoDichThanhToan.builder()
                .id(77L)
                .bookingId(15L)
                .customerId(5L)
                .amount(new BigDecimal("350000"))
                .currency("VND")
                .method("WALLET")
                .status(TrangThaiThanhToan.SUCCESS)
                .transactionCode("TX-WALLET-77")
                .currentAttemptReference("ATT-77")
                .build();

        when(khoGiaoDichThanhToan.findById(77L)).thenReturn(Optional.of(tx));
        when(khoGiaoDichThanhToan.save(any(GiaoDichThanhToan.class))).thenAnswer(inv -> inv.getArgument(0));

        // Chu don tai duoc file PDF hop le
        var kq = dichVuXuatHoaDonPdf.taiHoaDonTheoPaymentId(77L, 5L, "CUSTOMER");
        assertTrue(kq.fileName().endsWith(".pdf"));
        assertTrue(kq.pdfBytes().length > 500);
        assertEquals("%PDF-", new String(kq.pdfBytes(), 0, 5, StandardCharsets.US_ASCII));
        assertTrue(Files.exists(tempInvoiceDir.resolve(kq.fileName())));

        // Nguoi dung khac bi chan 403 (chong IDOR)
        LoiNghiepVu idorEx = assertThrows(LoiNghiepVu.class, () ->
                dichVuXuatHoaDonPdf.taiHoaDonTheoPaymentId(77L, 999L, "CUSTOMER"));
        assertEquals(HttpStatus.FORBIDDEN, idorEx.getStatus());
    }
}
