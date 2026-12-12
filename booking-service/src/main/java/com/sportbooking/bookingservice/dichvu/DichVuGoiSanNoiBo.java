/**
 * File: DichVuGoiSanNoiBo.java
 * Muc dich: Xu ly goi REST API noi bo sang Court Service bang RestClient co timeout & Correlation ID.
 */
package com.sportbooking.bookingservice.dichvu;

import com.sportbooking.bookingservice.dulieu.TraVeCauHinhSanNoiBo;
import com.sportbooking.bookingservice.ngoaile.LoiNghiepVu;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class DichVuGoiSanNoiBo {

    private final RestClient restClient;
    private final String internalApiKey;

    public DichVuGoiSanNoiBo(
            @Value("${court-service.url}") String courtServiceUrl,
            @Value("${internal.api-key}") String internalApiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(courtServiceUrl)
                .requestFactory(factory)
                .build();
        this.internalApiKey = internalApiKey;
    }

    public TraVeCauHinhSanNoiBo layCauHinhSan(Long courtId, LocalDate date) {
        try {
            var req = restClient.get()
                    .uri("/internal/v1/courts/{courtId}/booking-configuration?date={date}", courtId, date)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .header("X-Caller-Service", "booking-service");
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);
            return req.retrieve().body(TraVeCauHinhSanNoiBo.class);
        } catch (Exception ex) {
            log.error("Loi khi goi Court Service cho courtId={}: {}", courtId, ex.getMessage());
            throw new LoiNghiepVu(HttpStatus.BAD_GATEWAY, "COURT_SERVICE_UNAVAILABLE", "Không thể kết nối tới dịch vụ quản lý sân thi đấu.");
        }
    }

    /**
     * Goi batch endpoint de lay cau hinh nhieu san cung luc, khu tinh trang N+1 HTTP khi hien thi danh sach don.
     */
    public Map<Long, TraVeCauHinhSanNoiBo> layCauHinhSanHangLoat(Collection<Long> courtIds, LocalDate date) {
        if (courtIds == null || courtIds.isEmpty()) {
            return Collections.emptyMap();
        }
        String idsParam = courtIds.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        try {
            var req = restClient.get()
                    .uri("/internal/v1/courts/batch-configuration?courtIds={ids}&date={date}", idsParam, date)
                    .header("X-Internal-Api-Key", internalApiKey)
                    .header("X-Caller-Service", "booking-service");
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);

            List<TraVeCauHinhSanNoiBo> list = req.retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            Map<Long, TraVeCauHinhSanNoiBo> map = new HashMap<>();
            if (list != null) {
                for (TraVeCauHinhSanNoiBo item : list) {
                    if (item != null && item.getCourtId() != null) {
                        map.put(item.getCourtId(), item);
                    }
                }
            }
            return map;
        } catch (Exception ex) {
            log.warn("Khong the goi batch-configuration sang Court Service ({}), fallback lay tung san", ex.getMessage());
            Map<Long, TraVeCauHinhSanNoiBo> fallback = new HashMap<>();
            for (Long cid : courtIds.stream().distinct().toList()) {
                try {
                    TraVeCauHinhSanNoiBo cfg = layCauHinhSan(cid, date);
                    if (cfg != null) fallback.put(cid, cfg);
                } catch (Exception ignored) {
                }
            }
            return fallback;
        }
    }
}
