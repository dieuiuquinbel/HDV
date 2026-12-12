package com.sportbooking.paymentservice.hoadon;

import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

@Component
@Slf4j
public class LuuTruHoaDonLocal implements DichVuLuuTruHoaDon {

    private static final Pattern SAFE_FILENAME = Pattern.compile("^[A-Za-z0-9._-]+$");

    private final Path baseDir;

    public LuuTruHoaDonLocal(@Value("${app.invoice.storage-dir:./invoices}") String storageDir) {
        this.baseDir = Paths.get(storageDir).toAbsolutePath().normalize();
    }

    @Override
    public String luuFile(String tenFile, byte[] noiDung) {
        Path target = resolveSafe(tenFile);
        try {
            Files.createDirectories(baseDir);
            Files.write(target, noiDung);
            log.info("Da luu hoa don PDF tai: {}", target);
            return target.getFileName().toString();
        } catch (IOException ex) {
            log.error("Khong the luu file hoa don {}: {}", target, ex.getMessage());
            throw new LoiNghiepVu(HttpStatus.INTERNAL_SERVER_ERROR, "INVOICE_STORAGE_ERROR",
                    "Không thể lưu tệp hóa đơn.");
        }
    }

    @Override
    public byte[] docFile(String duongDanTuongDoi) {
        Path target = resolveSafe(duongDanTuongDoi);
        if (!Files.exists(target)) {
            throw new LoiNghiepVu(HttpStatus.NOT_FOUND, "INVOICE_FILE_NOT_FOUND",
                    "Không tìm thấy tệp hóa đơn.");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            log.error("Khong the doc file hoa don {}: {}", target, ex.getMessage());
            throw new LoiNghiepVu(HttpStatus.INTERNAL_SERVER_ERROR, "INVOICE_READ_ERROR",
                    "Không thể đọc tệp hóa đơn.");
        }
    }

    @Override
    public boolean tonTai(String duongDanTuongDoi) {
        if (duongDanTuongDoi == null || duongDanTuongDoi.isBlank()) {
            return false;
        }
        try {
            return Files.exists(resolveSafe(duongDanTuongDoi));
        } catch (LoiNghiepVu ex) {
            return false;
        }
    }

    private Path resolveSafe(String rawFileName) {
        if (rawFileName == null || !SAFE_FILENAME.matcher(rawFileName).matches()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_INVOICE_FILENAME",
                    "Tên tệp hóa đơn không hợp lệ.");
        }
        Path resolved = baseDir.resolve(rawFileName).normalize();
        if (!resolved.startsWith(baseDir)) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "PATH_TRAVERSAL_BLOCKED",
                    "Đường dẫn hóa đơn không hợp lệ.");
        }
        return resolved;
    }
}
