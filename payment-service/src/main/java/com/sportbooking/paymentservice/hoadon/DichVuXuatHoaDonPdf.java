package com.sportbooking.paymentservice.hoadon;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.sportbooking.paymentservice.khodulieu.KhoGiaoDichThanhToan;
import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import com.sportbooking.paymentservice.thucthe.GiaoDichThanhToan;
import com.sportbooking.paymentservice.thucthe.TrangThaiThanhToan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class DichVuXuatHoaDonPdf {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(VN_ZONE);
    private static final DateTimeFormatter DISPLAY_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy").withZone(VN_ZONE);

    private static final String[] REGULAR_FONT_CANDIDATES = {
            "liberation/LiberationSans-Regular.ttf",
            "org/librepdf/openpdf/fonts/liberation/LiberationSans-Regular.ttf",
            "fonts/LiberationSans-Regular.ttf",
            "fonts/Roboto-Regular.ttf"
    };
    private static final String[] BOLD_FONT_CANDIDATES = {
            "liberation/LiberationSans-Bold.ttf",
            "org/librepdf/openpdf/fonts/liberation/LiberationSans-Bold.ttf",
            "fonts/LiberationSans-Bold.ttf",
            "fonts/Roboto-Bold.ttf"
    };

    private final DichVuLuuTruHoaDon dichVuLuuTruHoaDon;
    private final KhoGiaoDichThanhToan khoGiaoDichThanhToan;
    private final TransactionTemplate transactionTemplate;

    public GiaoDichThanhToan damBaoDaXuatHoaDon(Long paymentId) {
        GiaoDichThanhToan tx = khoGiaoDichThanhToan.findById(paymentId)
                .orElseThrow(() -> new LoiNghiepVu(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Không tìm thấy giao dịch."));

        if (tx.getStatus() != TrangThaiThanhToan.SUCCESS && tx.getStatus() != TrangThaiThanhToan.REFUNDED) {
            throw new LoiNghiepVu(HttpStatus.CONFLICT, "INVOICE_NOT_AVAILABLE",
                    "Chỉ xuất hóa đơn cho giao dịch đã thanh toán thành công.");
        }

        if (tx.getInvoiceFilePath() != null && dichVuLuuTruHoaDon.tonTai(tx.getInvoiceFilePath())) {
            return tx;
        }

        Instant now = tx.getInvoiceGeneratedAt() != null ? tx.getInvoiceGeneratedAt() : Instant.now();
        String invoiceCode = (tx.getInvoiceCode() != null && !tx.getInvoiceCode().isBlank())
                ? tx.getInvoiceCode()
                : String.format("HD-%s-BK%d-PM%d", FILE_DATE_FMT.format(now), tx.getBookingId(), tx.getId());
        String fileName = invoiceCode + ".pdf";

        byte[] pdfBytes = taoNoiDungPdf(tx, invoiceCode, now);
        String savedPath = dichVuLuuTruHoaDon.luuFile(fileName, pdfBytes);

        return transactionTemplate.execute(status -> {
            GiaoDichThanhToan fresh = khoGiaoDichThanhToan.findById(tx.getId()).orElse(tx);
            fresh.setInvoiceCode(invoiceCode);
            fresh.setInvoiceFilePath(savedPath);
            fresh.setInvoiceGeneratedAt(now);
            return khoGiaoDichThanhToan.save(fresh);
        });
    }

    public void xuatHoaDonAnToan(Long paymentId) {
        try {
            damBaoDaXuatHoaDon(paymentId);
        } catch (Exception ex) {
            log.warn("Khong the tu dong xuat hoa don PDF cho paymentId={}: {}", paymentId, ex.getMessage());
        }
    }

    public KetQuaTaiHoaDon taiHoaDonTheoPaymentId(Long paymentId, Long userId, String userRole) {
        GiaoDichThanhToan tx = khoGiaoDichThanhToan.findById(paymentId)
                .orElseThrow(() -> new LoiNghiepVu(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Không tìm thấy giao dịch."));
        kiemTraQuyenTruyCap(tx, userId, userRole);
        return layKetQuaTai(tx.getId());
    }

    public KetQuaTaiHoaDon taiHoaDonTheoBookingId(Long bookingId, Long userId, String userRole) {
        GiaoDichThanhToan tx = khoGiaoDichThanhToan.findByBookingId(bookingId)
                .orElseThrow(() -> new LoiNghiepVu(HttpStatus.NOT_FOUND, "PAYMENT_NOT_FOUND", "Không tìm thấy giao dịch cho đơn đặt sân này."));
        kiemTraQuyenTruyCap(tx, userId, userRole);
        return layKetQuaTai(tx.getId());
    }

    private KetQuaTaiHoaDon layKetQuaTai(Long paymentId) {
        GiaoDichThanhToan updated = damBaoDaXuatHoaDon(paymentId);
        byte[] bytes = dichVuLuuTruHoaDon.docFile(updated.getInvoiceFilePath());
        String fileName = updated.getInvoiceCode() + ".pdf";
        return new KetQuaTaiHoaDon(fileName, bytes);
    }

    private void kiemTraQuyenTruyCap(GiaoDichThanhToan tx, Long userId, String userRole) {
        if ("ADMIN".equals(userRole)) {
            return;
        }
        if (userId == null || tx.getCustomerId() == null || !tx.getCustomerId().equals(userId)) {
            throw new LoiNghiepVu(HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền tải hóa đơn của giao dịch này.");
        }
    }

    private byte[] taoNoiDungPdf(GiaoDichThanhToan tx, String invoiceCode, Instant issuedAt) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 42, 42, 42, 42);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            BaseFont regularBf = loadUnicodeBaseFont(REGULAR_FONT_CANDIDATES, "C:/Windows/Fonts/arial.ttf");
            BaseFont boldBf = loadUnicodeBaseFont(BOLD_FONT_CANDIDATES, "C:/Windows/Fonts/arialbd.ttf");
            if (boldBf == null) {
                boldBf = regularBf;
            }

            Font titleFont = new Font(boldBf, 20, Font.BOLD, new Color(15, 118, 110));
            Font subtitleFont = new Font(regularBf, 10, Font.NORMAL, new Color(100, 116, 139));
            Font headingFont = new Font(boldBf, 13, Font.BOLD, new Color(15, 23, 42));
            Font labelFont = new Font(boldBf, 10.5f, Font.BOLD, new Color(51, 65, 85));
            Font valueFont = new Font(regularBf, 10.5f, Font.NORMAL, new Color(15, 23, 42));
            Font totalFont = new Font(boldBf, 14, Font.BOLD, new Color(5, 150, 105));
            Font footerFont = new Font(regularBf, 9, Font.ITALIC, new Color(100, 116, 139));

            // Header
            Paragraph brand = new Paragraph("ESPORTKING SMART SPORT BOOKING", titleFont);
            brand.setAlignment(Element.ALIGN_CENTER);
            doc.add(brand);

            Paragraph sub = new Paragraph("Hệ Thống Quản Lý & Đặt Sân Thể Thao Trực Tuyến — Hà Nội", subtitleFont);
            sub.setAlignment(Element.ALIGN_CENTER);
            sub.setSpacingAfter(14);
            doc.add(sub);

            Paragraph docTitle = new Paragraph("HÓA ĐƠN THANH TOÁN DỊCH VỤ ĐẶT SÂN", headingFont);
            docTitle.setAlignment(Element.ALIGN_CENTER);
            docTitle.setSpacingAfter(4);
            doc.add(docTitle);

            Paragraph codePara = new Paragraph("Số hóa đơn: " + invoiceCode, subtitleFont);
            codePara.setAlignment(Element.ALIGN_CENTER);
            codePara.setSpacingAfter(18);
            doc.add(codePara);

            // Thong tin chi tiet
            PdfPTable table = new PdfPTable(new float[]{3.4f, 6.6f});
            table.setWidthPercentage(100);
            table.setSpacingAfter(18);

            addRow(table, "Mã hóa đơn", invoiceCode, labelFont, valueFont);
            addRow(table, "Mã giao dịch", safe(tx.getTransactionCode()), labelFont, valueFont);
            addRow(table, "Mã đơn đặt sân", "#" + tx.getBookingId(), labelFont, valueFont);
            addRow(table, "Mã khách hàng", tx.getCustomerId() != null ? ("USER-" + tx.getCustomerId()) : "N/A", labelFont, valueFont);
            addRow(table, "Phương thức thanh toán", formatMethod(tx.getMethod()), labelFont, valueFont);
            addRow(table, "Trạng thái giao dịch", formatStatus(tx.getStatus()), labelFont, valueFont);
            addRow(table, "Thời gian xuất hóa đơn", DISPLAY_TIME_FMT.format(issuedAt) + " (GMT+7)", labelFont, valueFont);

            doc.add(table);

            // Bang tong tien
            PdfPTable totalTable = new PdfPTable(new float[]{6f, 4f});
            totalTable.setWidthPercentage(100);
            totalTable.setSpacingAfter(24);

            PdfPCell totalLabelCell = new PdfPCell(new Phrase("TỔNG SỐ TIỀN THANH TOÁN", headingFont));
            totalLabelCell.setBackgroundColor(new Color(240, 253, 250));
            totalLabelCell.setBorderColor(new Color(153, 246, 228));
            totalLabelCell.setPadding(12);

            PdfPCell totalValCell = new PdfPCell(new Phrase(formatVnd(tx.getAmount()), totalFont));
            totalValCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalValCell.setBackgroundColor(new Color(240, 253, 250));
            totalValCell.setBorderColor(new Color(153, 246, 228));
            totalValCell.setPadding(12);

            totalTable.addCell(totalLabelCell);
            totalTable.addCell(totalValCell);
            doc.add(totalTable);

            Paragraph note = new Paragraph(
                    "Lưu ý: Đây là hóa đơn điện tử xuất tự động từ hệ thống ESportKing Payment Service (Chế độ Demo Đồ Án). "
                            + "Quý khách vui lòng xuất trình mã QR Check-in khi đến sân.",
                    footerFont);
            note.setSpacingAfter(12);
            doc.add(note);

            Paragraph thanks = new Paragraph("Cảm ơn quý khách đã tin tưởng và sử dụng dịch vụ ESportKing!", labelFont);
            thanks.setAlignment(Element.ALIGN_CENTER);
            doc.add(thanks);

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            log.error("Loi tao PDF hoa don {}: {}", invoiceCode, ex.getMessage());
            throw new LoiNghiepVu(HttpStatus.INTERNAL_SERVER_ERROR, "INVOICE_PDF_ERROR",
                    "Không thể tạo tệp PDF hóa đơn.");
        }
    }

    private void addRow(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, labelFont));
        c1.setPadding(8);
        c1.setBackgroundColor(new Color(248, 250, 252));
        c1.setBorderColor(new Color(226, 232, 240));

        PdfPCell c2 = new PdfPCell(new Phrase(value, valueFont));
        c2.setPadding(8);
        c2.setBorderColor(new Color(226, 232, 240));

        table.addCell(c1);
        table.addCell(c2);
    }

    private BaseFont loadUnicodeBaseFont(String[] classpathCandidates, String windowsFallbackPath) throws Exception {
        for (String path : classpathCandidates) {
            ClassPathResource res = new ClassPathResource(path);
            if (res.exists()) {
                try (InputStream is = res.getInputStream()) {
                    byte[] fontBytes = is.readAllBytes();
                    return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, fontBytes, null);
                }
            }
        }
        if (windowsFallbackPath != null && Files.exists(Path.of(windowsFallbackPath))) {
            return BaseFont.createFont(windowsFallbackPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        }
        return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
    }

    private String formatVnd(BigDecimal amount) {
        if (amount == null) {
            return "0 VNĐ";
        }
        NumberFormat nf = NumberFormat.getInstance(Locale.of("vi", "VN"));
        return nf.format(amount.longValue()) + " VNĐ";
    }

    private String formatMethod(String method) {
        if (method == null) return "Chuyển khoản / Demo";
        return switch (method.toUpperCase()) {
            case "WALLET" -> "Ví Điện Tử SportPay";
            case "VIETQR" -> "Chuyển khoản VietQR";
            case "CARD", "VISA" -> "Thẻ Quốc Tế (Visa/Mastercard)";
            default -> "Thanh toán trực tuyến (Demo)";
        };
    }

    private String formatStatus(TrangThaiThanhToan status) {
        if (status == null) return "N/A";
        return switch (status) {
            case SUCCESS -> "ĐÃ THANH TOÁN THÀNH CÔNG";
            case REFUNDED -> "ĐÃ HOÀN TIỀN VÀO VÍ";
            case PENDING -> "ĐANG CHỜ THANH TOÁN";
            case FAILED -> "THẤT BẠI";
            case REJECTED_EXPIRED -> "ĐÃ HẾT HẠN";
        };
    }

    private String safe(String s) {
        return s != null ? s : "N/A";
    }

    public record KetQuaTaiHoaDon(String fileName, byte[] pdfBytes) {
    }
}
