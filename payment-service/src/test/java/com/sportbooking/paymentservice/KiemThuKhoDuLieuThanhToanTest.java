package com.sportbooking.paymentservice;

import com.sportbooking.paymentservice.khodulieu.KhoDoiSoatThanhToan;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop"})
class KiemThuKhoDuLieuThanhToanTest {
    @Autowired
    KhoDoiSoatThanhToan khoDoiSoat;

    @Test
    void testTatCaRepositoryKhoiDongVaTruyVanDoiSoatHopLe() {
        assertTrue(khoDoiSoat.findTop20ByStatusOrderByIdAsc("RECONCILIATION_REQUIRED").isEmpty());
    }
}
