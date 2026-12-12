/**
 * File: BoLocBaoMatVaCsrf.java
 * Muc dich: Bo loc toan cuc (GlobalFilter) tai API Gateway de kiem tra bao mat, chan duong dan noi bo, rate limit, Correlation ID va xac thuc CSRF.
 */
package com.sportbooking.apigateway.cauhinh;

import com.sportbooking.apigateway.dichvu.DichVuKiemTraToken;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
@Slf4j
public class BoLocBaoMatVaCsrf implements GlobalFilter, Ordered {

    private static final int AUTH_RATE_LIMIT_PER_MIN = 40;
    private static final int AI_RATE_LIMIT_PER_MIN = 25;
    private static final int MAX_RATE_BUCKET_ENTRIES = 10_000;

    private final DichVuKiemTraToken dichVuKiemTraToken;

    @Value("${gateway.token:sport-gateway-verified-token-2026}")
    private String gatewayToken = "sport-gateway-verified-token-2026";

    private final Map<String, RateBucket> rateBuckets = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        // 0. Correlation ID xuyen suot 6 microservices
        String incomingCorrId = request.getHeaders().getFirst("X-Correlation-Id");
        String correlationId = (incomingCorrId != null && !incomingCorrId.isBlank() && incomingCorrId.length() <= 64)
                ? incomingCorrId.trim()
                : UUID.randomUUID().toString();
        exchange.getResponse().getHeaders().set("X-Correlation-Id", correlationId);

        // 1. Chan tuyet doi cac request cong khai goi vao duong dan noi bo /internal/**
        if (path.contains("/internal/")) {
            log.warn("[{}] Phat hien yeu cau cong khai truy cap duong dan noi bo: {}", correlationId, path);
            return phanHoiLoi(exchange, HttpStatus.FORBIDDEN, "FORBIDDEN", "Khong duoc phep truy cap duong dan noi bo");
        }

        // 1.5. Rate limiting bao ve cho /auth/** va /bookings/assistant/**
        if (method == HttpMethod.POST && (path.startsWith("/api/v1/auth/") || path.startsWith("/api/v1/bookings/assistant/"))) {
            String clientIp = layClientIp(request);
            boolean isAi = path.startsWith("/api/v1/bookings/assistant/");
            int limit = isAi ? AI_RATE_LIMIT_PER_MIN : AUTH_RATE_LIMIT_PER_MIN;
            String bucketKey = (isAi ? "ai:" : "auth:") + clientIp;
            if (!kiemTraRateLimit(bucketKey, limit)) {
                log.warn("[{}] Vuot gioi han tan suat truy cap {} tu IP {}", correlationId, path, clientIp);
                return phanHoiLoi(exchange, HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED",
                        "Ban thao tac qua nhanh, vui long thu lai sau 1 phut.");
            }
        }

        // Xoa cac header gia mao tu ben ngoai (client khong the tu truyen X-User-* / X-Gateway-Token)
        ServerHttpRequest.Builder requestBuilder = request.mutate();
        requestBuilder.headers(httpHeaders -> {
            httpHeaders.remove("X-User-Id");
            httpHeaders.remove("X-User-Email");
            httpHeaders.remove("X-User-Role");
            httpHeaders.remove("X-Gateway-Token");
            httpHeaders.set("X-Correlation-Id", correlationId);
        });

        // 2. Kiem tra CSRF (Double Submit Cookie) cho cac yeu cau thay doi du lieu (POST, PUT, PATCH, DELETE)
        boolean isPublicAuth = path.startsWith("/api/v1/auth/login")
                || path.startsWith("/api/v1/auth/register")
                || path.startsWith("/api/v1/auth/csrf")
                || path.startsWith("/api/v1/auth/verify-otp")
                || path.startsWith("/api/v1/auth/resend-otp");

        if (!isPublicAuth && (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH || method == HttpMethod.DELETE)) {
            HttpCookie csrfCookie = request.getCookies().getFirst("XSRF-TOKEN");
            String csrfHeader = request.getHeaders().getFirst("X-CSRF-Token");

            if (csrfCookie == null || csrfHeader == null || !csrfCookie.getValue().equals(csrfHeader) || csrfHeader.trim().isEmpty()) {
                log.warn("[{}] Loi CSRF cho duong dan: {}", correlationId, path);
                return phanHoiLoi(exchange, HttpStatus.FORBIDDEN, "CSRF_TOKEN_INVALID", "Yeu cau thieu hoac sai ma CSRF token hop le");
            }
        }

        // 3. Trich xuat JWT tu cookie access_token
        HttpCookie jwtCookie = request.getCookies().getFirst("access_token");

        if (jwtCookie != null && !jwtCookie.getValue().trim().isEmpty()) {
            Claims claims = dichVuKiemTraToken.giaiMaToken(jwtCookie.getValue());
            if (claims != null) {
                Long userId = parseLong(claims.get("userId"));
                String email = claims.get("email", String.class);
                String role = claims.get("role", String.class);
                Integer tokenVersion = parseInt(claims.get("tokenVersion"), 0);

                if (userId != null) {
                    final Long finalUserId = userId;
                    final String finalEmail = email;
                    final String finalRole = role;

                    return dichVuKiemTraToken.phienHopLe(finalUserId, tokenVersion)
                            .flatMap(hopLe -> {
                                if (Boolean.TRUE.equals(hopLe)) {
                                    requestBuilder.header("X-User-Id", String.valueOf(finalUserId));
                                    if (finalEmail != null) requestBuilder.header("X-User-Email", finalEmail);
                                    if (finalRole != null) requestBuilder.header("X-User-Role", finalRole);
                                } else {
                                    log.warn("[{}] Token cua user {} da bi vo hieu hoa", correlationId, finalUserId);
                                }
                                requestBuilder.header("X-Gateway-Token", gatewayToken);
                                return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
                            });
                }
            }
        }

        requestBuilder.header("X-Gateway-Token", gatewayToken);
        return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
    }

    private boolean kiemTraRateLimit(String key, int limitPerMinute) {
        long nowMin = Instant.now().getEpochSecond() / 60;
        if (rateBuckets.size() > MAX_RATE_BUCKET_ENTRIES) {
            rateBuckets.entrySet().removeIf(e -> e.getValue().windowMinute < nowMin);
        }
        RateBucket bucket = rateBuckets.compute(key, (k, existing) -> {
            if (existing == null || existing.windowMinute != nowMin) {
                return new RateBucket(nowMin, new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        return bucket.count.get() <= limitPerMinute;
    }

    private String layClientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        return remote != null && remote.getAddress() != null ? remote.getAddress().getHostAddress() : "unknown";
    }

    private Long parseLong(Object obj) {
        if (obj instanceof Number n) return n.longValue();
        if (obj != null) {
            try {
                return Long.parseLong(obj.toString());
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private Integer parseInt(Object obj, int fallback) {
        if (obj instanceof Number n) return n.intValue();
        if (obj != null) {
            try {
                return Integer.parseInt(obj.toString());
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }

    private Mono<Void> phanHoiLoi(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String safePath = escapeJson(exchange.getRequest().getURI().getPath());
        String json = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"code\":\"%s\",\"message\":\"%s\",\"path\":\"%s\"}",
                Instant.now().toString(), status.value(), escapeJson(code), escapeJson(message), safePath
        );

        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    @Override
    public int getOrder() {
        return -100;
    }

    private record RateBucket(long windowMinute, AtomicInteger count) {
    }
}
