package com.sportbooking.bookingservice.thucthe;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "user_vouchers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VoucherNguoiDung {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "voucher_code", nullable = false, length = 50)
    private String voucherCode;

    @Column(name = "source", nullable = false, length = 20)
    private String source; // SAVED | REDEEMED

    @Column(name = "points_spent", nullable = false)
    private Integer pointsSpent;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (source == null || source.isBlank()) source = "SAVED";
        if (pointsSpent == null) pointsSpent = 0;
        if (createdAt == null) createdAt = Instant.now();
    }
}
