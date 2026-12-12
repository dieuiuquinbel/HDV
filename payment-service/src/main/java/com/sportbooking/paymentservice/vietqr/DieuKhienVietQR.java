/**
 * File: DieuKhienVietQR.java
 * Muc dich: Controller tiep nhan yeu cau tao va quet ma QR chuyen khoan Techcombank (VietQR).
 * Chuc nang: GET /payments/{id}/vietqr, POST /payments/vietqr/scan (ho tro multipart file hoac JSON base64).
 */
package com.sportbooking.paymentservice.vietqr;

import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
@Tag(name = "VietQR Techcombank", description = "API sinh va quet ma QR chuyen khoan Ngan hang Techcombank")
public class DieuKhienVietQR {

    private static final long MAX_QR_FILE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/jpg", "image/webp");

    private final DichVuVietQR dichVuVietQR;

    @Operation(summary = "Lay thong tin va ma QR chuyen khoan Techcombank cho giao dich")
    @GetMapping("/{id}/vietqr")
    public ResponseEntity<TraVeVietQR> layThongTinVietQR(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        if (userId == null) {
            throw new LoiNghiepVu(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Yeu cau dang nhap");
        }
        return ResponseEntity.ok(dichVuVietQR.taoVietQRChoGiaoDich(id, userId, userRole));
    }

    @Operation(summary = "Quet va giai ma QR chuyen khoan tu chuoi Base64 hoac text")
    @PostMapping("/vietqr/scan")
    public ResponseEntity<Map<String, Object>> quetMaQrTuJson(
            @RequestBody Map<String, String> yeuCau,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            throw new LoiNghiepVu(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Yeu cau dang nhap");
        }
        String data = yeuCau != null ? yeuCau.get("data") : null;
        return ResponseEntity.ok(dichVuVietQR.quetMaQrTuBase64(data));
    }

    @Operation(summary = "Quet va giai ma QR chuyen khoan tu file anh upload")
    @PostMapping(value = "/vietqr/scan-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> quetMaQrTuFile(
            @RequestParam("file") MultipartFile file,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) throws IOException {
        if (userId == null) {
            throw new LoiNghiepVu(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Yeu cau dang nhap");
        }
        if (file == null || file.isEmpty()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "Vui long chon tep anh QR");
        }
        if (file.getSize() > MAX_QR_FILE_BYTES) {
            throw new LoiNghiepVu(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "Kich thuoc anh QR toi da 5MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INVALID_FILE_TYPE", "Chi chap nhan anh PNG, JPG hoac WEBP");
        }
        return ResponseEntity.ok(dichVuVietQR.quetMaQrTuDuLieuAnh(file.getInputStream()));
    }
}
