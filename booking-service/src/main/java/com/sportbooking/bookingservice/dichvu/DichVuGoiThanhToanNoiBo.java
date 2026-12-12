/**
 * File: DichVuGoiThanhToanNoiBo.java
 * Muc dich: Xu ly goi REST API noi bo sang Payment Service co timeout va Correlation ID.
 */
package com.sportbooking.bookingservice.dichvu;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;

@Service
@Slf4j
public class DichVuGoiThanhToanNoiBo {

    private final RestClient restClient;
    private final String internalApiKey;

    public DichVuGoiThanhToanNoiBo(
            @Value("${payment-service.url}") String paymentServiceUrl,
            @Value("${internal.api-key}") String internalApiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(paymentServiceUrl)
                .requestFactory(factory)
                .build();
        this.internalApiKey = internalApiKey;
    }

    public void tuChoiThanhToan(Long bookingId, String lyDo) {
        try {
            var req = restClient.post()
                    .uri("/internal/v1/payments/booking/{bookingId}/reject-pending?reason={reason}", bookingId, lyDo)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .header("X-Caller-Service", "booking-service");
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);
            req.retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Khong the thong bao reject sang Payment Service cho bookingId={}: {}", bookingId, ex.getMessage());
        }
    }

    public boolean yeuCauHoanTien(Long bookingId, String lyDo) {
        return yeuCauHoanTien(bookingId, null, lyDo);
    }

    public boolean yeuCauHoanTien(Long bookingId, BigDecimal amount, String lyDo) {
        try {
            var req = restClient.post()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path("/internal/v1/payments/booking/{bookingId}/refund");
                        if (amount != null) {
                            builder.queryParam("amount", amount);
                        }
                        if (lyDo != null) {
                            builder.queryParam("reason", lyDo);
                        }
                        return builder.build(bookingId);
                    })
                    .header("X-Internal-Api-Key", internalApiKey)
                    .header("X-Caller-Service", "booking-service");
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);

            req.retrieve().toBodilessEntity();
            log.info("Da gui yeu cau hoan tien thanh cong cho bookingId={} voi so tien: {}", bookingId, amount);
            return true;
        } catch (Exception ex) {
            log.error("Khong the yeu cau hoan tien sang Payment Service cho bookingId={}: {}", bookingId, ex.getMessage());
            return false;
        }
    }
}
