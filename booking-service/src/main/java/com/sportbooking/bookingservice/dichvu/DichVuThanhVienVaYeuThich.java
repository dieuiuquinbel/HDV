package com.sportbooking.bookingservice.dichvu;

import com.sportbooking.bookingservice.khodulieu.KhoDonDatSan;
import com.sportbooking.bookingservice.khodulieu.KhoMaUuDai;
import com.sportbooking.bookingservice.khodulieu.KhoSanYeuThich;
import com.sportbooking.bookingservice.khodulieu.KhoVoucherNguoiDung;
import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import com.sportbooking.bookingservice.thucthe.DonDatSan;
import com.sportbooking.bookingservice.thucthe.SanYeuThichNguoiDung;
import com.sportbooking.bookingservice.thucthe.VoucherNguoiDung;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DichVuThanhVienVaYeuThich {

    private record GoiDoiDiem(String code, String title, int pointsCost, int minTierOrder, String minTierLabel) {}

    private static final Map<String, GoiDoiDiem> GOI_DOI_DIEM = Map.of(
            "DONG20K", new GoiDoiDiem("DONG20K", "Voucher Giảm 20.000đ", 200, 0, "Hạng Đồng+"),
            "BAC40K", new GoiDoiDiem("BAC40K", "Voucher Giảm 40.000đ", 400, 0, "Hạng Đồng+"),
            "VANG70K", new GoiDoiDiem("VANG70K", "Voucher Giảm 70.000đ", 700, 1, "Hạng Bạc+"),
            "KIMCUONG100K", new GoiDoiDiem("KIMCUONG100K", "Voucher VIP Giảm 100.000đ", 1000, 2, "Hạng Vàng+")
    );

    private final KhoDonDatSan khoDonDatSan;
    private final KhoMaUuDai khoMaUuDai;
    private final KhoVoucherNguoiDung khoVoucherNguoiDung;
    private final KhoSanYeuThich khoSanYeuThich;

    private int tinhDiemTuSoTien(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return 0;
        return (amount.longValue() / 10000L) > Integer.MAX_VALUE / 10
                ? Integer.MAX_VALUE
                : (int) ((amount.longValue() / 10000L) * 10L);
    }

    private int xacDinhCapHang(int diemThanhTich) {
        if (diemThanhTich >= 3500) return 3; // DIAMOND
        if (diemThanhTich >= 1500) return 2; // GOLD
        if (diemThanhTich >= 500) return 1;  // SILVER
        return 0;                            // BRONZE
    }

    private String tenMaHang(int capHang) {
        return switch (capHang) {
            case 3 -> "DIAMOND";
            case 2 -> "GOLD";
            case 1 -> "SILVER";
            default -> "BRONZE";
        };
    }

    @Transactional(readOnly = true)
    public Map<String, Object> layKhoVoucherVaDiem(Long userId) {
        List<DonDatSan> donCuaUser = khoDonDatSan.findByCustomerId(userId);
        BigDecimal tongChiTieu = BigDecimal.ZERO;
        int diemThanhTich = 0;
        for (DonDatSan d : donCuaUser) {
            if (d.getTotalAmount() != null) {
                tongChiTieu = tongChiTieu.add(d.getTotalAmount());
                diemThanhTich += tinhDiemTuSoTien(d.getTotalAmount());
            }
        }

        List<VoucherNguoiDung> records = khoVoucherNguoiDung.findByUserIdOrderByCreatedAtDesc(userId);
        Set<String> savedCodes = new LinkedHashSet<>();
        savedCodes.add("CHAOBANMOI");
        Set<String> redeemedCodes = new LinkedHashSet<>();
        List<Map<String, Object>> redemptions = new ArrayList<>();
        int diemDaDoi = 0;

        for (VoucherNguoiDung r : records) {
            String code = r.getVoucherCode().toUpperCase(Locale.ROOT);
            savedCodes.add(code);
            if ("REDEEMED".equalsIgnoreCase(r.getSource())) {
                redeemedCodes.add(code);
                int spent = r.getPointsSpent() != null ? r.getPointsSpent() : 0;
                diemDaDoi += spent;
                GoiDoiDiem goi = GOI_DOI_DIEM.get(code);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", String.valueOf(r.getId()));
                item.put("code", code);
                item.put("title", goi != null ? goi.title() : ("Voucher " + code));
                item.put("pointsSpent", spent);
                item.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
                redemptions.add(item);
            }
        }

        int diemTieuDung = Math.max(0, diemThanhTich - diemDaDoi);
        int capHang = xacDinhCapHang(diemThanhTich);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("savedCodes", new ArrayList<>(savedCodes));
        result.put("redeemedCodes", new ArrayList<>(redeemedCodes));
        result.put("redemptions", redemptions);
        result.put("orderCount", donCuaUser.size());
        result.put("totalSpend", tongChiTieu);
        result.put("achievementPoints", diemThanhTich);
        result.put("spentPoints", diemDaDoi);
        result.put("availablePoints", diemTieuDung);
        result.put("tierId", tenMaHang(capHang));
        return result;
    }

    @Transactional
    public Map<String, Object> luuVoucher(Long userId, String rawCode) {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "VOUCHER_CODE_REQUIRED", "Vui lòng chọn mã voucher cần lưu.");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (GOI_DOI_DIEM.containsKey(code)) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "REWARD_VOUCHER_REQUIRES_REDEEM",
                    "Mã này thuộc kho đổi điểm thành viên, vui lòng đổi bằng điểm tiêu dùng.");
        }
        if (khoMaUuDai.findByCodeIgnoreCaseAndActiveTrue(code).isEmpty()) {
            throw new LoiNghiepVu(HttpStatus.NOT_FOUND, "VOUCHER_NOT_FOUND", "Mã ưu đãi không tồn tại hoặc đã hết hiệu lực.");
        }
        if (!khoVoucherNguoiDung.existsByUserIdAndVoucherCodeIgnoreCaseAndSource(userId, code, "SAVED")) {
            khoVoucherNguoiDung.save(VoucherNguoiDung.builder()
                    .userId(userId)
                    .voucherCode(code)
                    .source("SAVED")
                    .pointsSpent(0)
                    .build());
        }
        return layKhoVoucherVaDiem(userId);
    }

    @Transactional
    public Map<String, Object> doiDiemLayVoucher(Long userId, String rawCode) {
        if (rawCode == null || rawCode.trim().isEmpty()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "VOUCHER_CODE_REQUIRED", "Vui lòng chọn gói voucher cần đổi.");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        GoiDoiDiem goi = GOI_DOI_DIEM.get(code);
        if (goi == null) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "REWARD_NOT_FOUND", "Gói voucher đổi điểm không tồn tại.");
        }

        Map<String, Object> hienTai = layKhoVoucherVaDiem(userId);
        int diemThanhTich = (int) hienTai.get("achievementPoints");
        int diemTieuDung = (int) hienTai.get("availablePoints");
        int capHang = xacDinhCapHang(diemThanhTich);

        if (capHang < goi.minTierOrder()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "TIER_NOT_ELIGIBLE",
                    "Cần đạt từ " + goi.minTierLabel() + " để đổi mã " + goi.code() + ".");
        }
        if (diemTieuDung < goi.pointsCost()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "INSUFFICIENT_POINTS",
                    "Điểm tiêu dùng chưa đủ (" + diemTieuDung + "/" + goi.pointsCost() + " điểm).");
        }

        khoVoucherNguoiDung.save(VoucherNguoiDung.builder()
                .userId(userId)
                .voucherCode(goi.code())
                .source("REDEEMED")
                .pointsSpent(goi.pointsCost())
                .build());

        Map<String, Object> updated = layKhoVoucherVaDiem(userId);
        updated.put("redeemedCode", goi.code());
        updated.put("pointsCost", goi.pointsCost());
        return updated;
    }

    @Transactional(readOnly = true)
    public List<String> laySanYeuThich(Long userId) {
        return khoSanYeuThich.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(SanYeuThichNguoiDung::getCourtCode)
                .toList();
    }

    @Transactional
    public Map<String, Object> toggleSanYeuThich(Long userId, String rawCourtCode) {
        if (rawCourtCode == null || rawCourtCode.trim().isEmpty()) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "COURT_CODE_REQUIRED", "Thiếu mã sân cần lưu yêu thích.");
        }
        String courtCode = rawCourtCode.trim().toUpperCase(Locale.ROOT);
        if (courtCode.length() > 50) {
            throw new LoiNghiepVu(HttpStatus.BAD_REQUEST, "COURT_CODE_INVALID", "Mã sân không hợp lệ.");
        }

        Optional<SanYeuThichNguoiDung> existing = khoSanYeuThich.findByUserIdAndCourtCodeIgnoreCase(userId, courtCode);
        boolean added;
        if (existing.isPresent()) {
            khoSanYeuThich.delete(existing.get());
            added = false;
        } else {
            khoSanYeuThich.save(SanYeuThichNguoiDung.builder()
                    .userId(userId)
                    .courtCode(courtCode)
                    .build());
            added = true;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("added", added);
        result.put("courtCode", courtCode);
        result.put("favorites", laySanYeuThich(userId));
        return result;
    }
}
