package com.sportbooking.notificationservice.dichvu;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Map;

@Service
@Slf4j
public class DichVuGoiUserNoiBo {

    private final RestClient restClient;
    private final String internalApiKey;

    public DichVuGoiUserNoiBo(
            @Value("${user-service.url:http://localhost:8081}") String userServiceUrl,
            @Value("${internal.api-key}") String internalApiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(userServiceUrl)
                .requestFactory(factory)
                .build();
        this.internalApiKey = internalApiKey;
    }

    public Map<String, Object> layThongTinLienHe(Long userId) {
        if (userId == null) return null;
        try {
            var req = restClient.get()
                    .uri("/internal/v1/users/{id}/contact", userId)
                    .header("X-Internal-Api-Key", internalApiKey);
            String corrId = MDC.get("correlationId");
            if (corrId != null) req.header("X-Correlation-Id", corrId);
            return req.retrieve().body(new ParameterizedTypeReference<>() {});
        } catch (Exception ex) {
            log.warn("[UserClient] Khong the lay email cho userId={}: {}", userId, ex.getMessage());
            return null;
        }
    }
}
