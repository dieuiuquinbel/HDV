/**
 * File: DichVuGoiDatSanNoiBo.java
 * Muc dich: Xu ly goi REST API sang Booking Service bang RestClient co timeout ngan va retry nhanh (doi soat nen xu ly truong hop mang die lau).
 */
package com.sportbooking.paymentservice.dichvu;

import com.sportbooking.paymentservice.dulieu.TraVeThanhToanNoiBo;
import com.sportbooking.paymentservice.ngoaile.LoiNghiepVu;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Service
@Slf4j
public class DichVuGoiDatSanNoiBo {

    private final RestClient restClient;
    private final String internalApiKey;

    public DichVuGoiDatSanNoiBo(
            @Value("${booking-service.url}") String bookingServiceUrl,
            @Value("${internal.api-key}") String internalApiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(bookingServiceUrl)
                .requestFactory(factory)
                .build();
        this.internalApiKey = internalApiKey;
    }

    public TraVeThanhToanNoiBo layThongTinThanhToan(Long bookingId) {
        try {
            var req = restClient.get()
                    .uri("/internal/v1/bookings/{bookingId}/payable-summary", bookingId)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .header("X-Caller-Service", "payment-service");
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);
            return req.retrieve().body(TraVeThanhToanNoiBo.class);
        } catch (HttpClientErrorException ex) {
            log.error("Loi Client khi goi Booking Service bookingId={}: {}", bookingId, ex.getStatusCode());
            throw new LoiNghiepVu(HttpStatus.valueOf(ex.getStatusCode().value()), "BOOKING_ERROR", "Đơn đặt sân không hợp lệ hoặc không tồn tại.");
        } catch (Exception ex) {
            log.error("Loi khi ket noi Booking Service: {}", ex.getMessage());
            throw new LoiNghiepVu(HttpStatus.BAD_GATEWAY, "BOOKING_SERVICE_UNAVAILABLE", "Không thể kết nối tới dịch vụ đặt sân.");
        }
    }

    public boolean xacNhanThanhToan(Long bookingId, Long paymentId, String attemptReference, Instant paidAt) {
        // Retry nhanh (200ms, 600ms) de khong chan Tomcat thread; loi dai han se do TacVuDoiSoatThanhToan xu ly
        long[] delays = {200L, 600L};
        Map<String, Object> body = Map.of(
                "paymentId", paymentId,
                "attemptReference", attemptReference,
                "paidAt", paidAt
        );

        for (int i = 0; i < 3; i++) {
            try {
                var req = restClient.post()
                        .uri("/internal/v1/bookings/{bookingId}/payment-confirmation", bookingId)
                        .header("X-Internal-Api-Key", internalApiKey)
                        .header("X-Caller-Service", "payment-service");
                String corrId = MDC.get("correlationId");
                if (corrId != null) req.header("X-Correlation-Id", corrId);

                req.body(body).retrieve().toBodilessEntity();
                log.info("Xac nhan thanh toan thanh cong sang Booking Service cho bookingId={}", bookingId);
                return true;
            } catch (HttpClientErrorException.Conflict conflictEx) {
                log.warn("Booking Service tu choi xac nhan vi don dat da het han hoac bi huy: {}", conflictEx.getMessage());
                throw new LoiNghiepVu(HttpStatus.CONFLICT, "BOOKING_NOT_PAYABLE", "Don dat da het han hoac da bi huy");
            } catch (Exception ex) {
                log.warn("Lan thu {}/3 goi callback xac nhan sang Booking Service that bai: {}", i + 1, ex.getMessage());
                if (i < delays.length) {
                    try {
                        Thread.sleep(delays[i]);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                }
            }
        }
        return false;
    }
}
