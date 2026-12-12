package com.sportbooking.bookingservice.khodulieu;

import com.sportbooking.bookingservice.thucthe.VoucherNguoiDung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KhoVoucherNguoiDung extends JpaRepository<VoucherNguoiDung, Long> {
    List<VoucherNguoiDung> findByUserIdOrderByCreatedAtDesc(Long userId);
    boolean existsByUserIdAndVoucherCodeIgnoreCaseAndSource(Long userId, String voucherCode, String source);
}
