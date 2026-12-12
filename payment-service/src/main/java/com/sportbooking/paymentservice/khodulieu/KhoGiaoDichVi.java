package com.sportbooking.paymentservice.khodulieu;

import com.sportbooking.paymentservice.thucthe.GiaoDichVi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KhoGiaoDichVi extends JpaRepository<GiaoDichVi, Long> {

    List<GiaoDichVi> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<GiaoDichVi> findByUserIdAndReferenceId(Long userId, String referenceId);
}
