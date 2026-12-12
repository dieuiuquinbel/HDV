package com.sportbooking.notificationservice.cauhinh;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BoLocXacThucGateway extends OncePerRequestFilter {

    @Value("${gateway.token:sport-gateway-verified-token-2026}")
    private String expectedGatewayToken = "sport-gateway-verified-token-2026";

    @Value("${gateway.enforce-token:true}")
    private boolean enforceToken = true;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String corrId = request.getHeader("X-Correlation-Id");
        if (corrId == null || corrId.isBlank()) {
            corrId = UUID.randomUUID().toString();
        }
        MDC.put("correlationId", corrId);
        response.setHeader("X-Correlation-Id", corrId);

        try {
            if (enforceToken && !laDuongDanBoQua(request)) {
                String actual = request.getHeader("X-Gateway-Token");
                if (actual == null || !MessageDigest.isEqual(
                        expectedGatewayToken.getBytes(StandardCharsets.UTF_8),
                        actual.getBytes(StandardCharsets.UTF_8))) {
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write("{\"status\":403,\"code\":\"DIRECT_ACCESS_FORBIDDEN\",\"message\":\"Yeu cau phai di qua API Gateway\"}");
                    return;
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("correlationId");
        }
    }

    private boolean laDuongDanBoQua(HttpServletRequest req) {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String uri = req.getRequestURI();
        return uri.startsWith("/internal/")
                || uri.startsWith("/actuator")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/v3/api-docs");
    }
}
