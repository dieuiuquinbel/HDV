package com.sportbooking.bookingservice.khodulieu;

import com.sportbooking.bookingservice.thucthe.SanYeuThichNguoiDung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KhoSanYeuThich extends JpaRepository<SanYeuThichNguoiDung, Long> {
    List<SanYeuThichNguoiDung> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<SanYeuThichNguoiDung> findByUserIdAndCourtCodeIgnoreCase(Long userId, String courtCode);
}
