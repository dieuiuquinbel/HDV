package com.sportbooking.bookingservice.dieukhien;

import com.sportbooking.bookingservice.dichvu.DichVuThanhVienVaYeuThich;
import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class DieuKhienThanhVienVaYeuThich {

    private final DichVuThanhVienVaYeuThich dichVuThanhVienVaYeuThich;

    private Long yeuCauDangNhap(Long userId) {
        if (userId == null) {
            throw new LoiNghiepVu(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Vui lòng đăng nhập để sử dụng tính năng này.");
        }
        return userId;
    }

    @GetMapping("/vouchers/me")
    public ResponseEntity<Map<String, Object>> layKhoVoucherVaDiem(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ResponseEntity.ok(dichVuThanhVienVaYeuThich.layKhoVoucherVaDiem(yeuCauDangNhap(userId)));
    }

    @PostMapping("/vouchers/me/save")
    public ResponseEntity<Map<String, Object>> luuVoucher(
            @RequestBody(required = false) Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        String code = body != null ? body.get("code") : null;
        return ResponseEntity.ok(dichVuThanhVienVaYeuThich.luuVoucher(yeuCauDangNhap(userId), code));
    }

    @PostMapping("/vouchers/me/redeem")
    public ResponseEntity<Map<String, Object>> doiDiemLayVoucher(
            @RequestBody(required = false) Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        String code = body != null ? body.get("code") : null;
        return ResponseEntity.ok(dichVuThanhVienVaYeuThich.doiDiemLayVoucher(yeuCauDangNhap(userId), code));
    }

    @GetMapping("/bookings/favorites")
    public ResponseEntity<List<String>> laySanYeuThich(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ResponseEntity.ok(dichVuThanhVienVaYeuThich.laySanYeuThich(yeuCauDangNhap(userId)));
    }

    @PostMapping("/bookings/favorites/toggle")
    public ResponseEntity<Map<String, Object>> toggleSanYeuThich(
            @RequestBody(required = false) Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        String courtCode = body != null ? body.get("courtCode") : null;
        return ResponseEntity.ok(dichVuThanhVienVaYeuThich.toggleSanYeuThich(yeuCauDangNhap(userId), courtCode));
    }
}
