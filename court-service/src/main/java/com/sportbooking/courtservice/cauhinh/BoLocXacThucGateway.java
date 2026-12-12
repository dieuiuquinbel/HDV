package com.sportbooking.courtservice.cauhinh;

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

/**
 * Bộ lọc bảo vệ các endpoint của Court Service trước truy cập trực tiếp.
 * Lọc này xác thực mã gateway, tạo mã tương quan cho việc truy vết log
 * và cho phép CORS preflight cùng các đường dẫn nội bộ hoặc tài liệu hoạt động.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BoLocXacThucGateway extends OncePerRequestFilter {

    // Mã bí mật dùng để xác nhận request đã đi qua API Gateway.
    @Value("${gateway.token:sport-gateway-verified-token-2026}")
    private String expectedGatewayToken = "sport-gateway-verified-token-2026";

    // Bật/tắt bắt buộc kiểm tra mã gateway; có thể cấu hình trong application properties.
    @Value("${gateway.enforce-token:true}")
    private boolean enforceToken = true;

    /**
     * Xử lý mỗi HTTP request một lần:
     * - Tạo hoặc lấy X-Correlation-Id để theo dõi request xuyên suốt hệ thống.
     * - Từ chối request trực tiếp khi thiếu hoặc sai X-Gateway-Token.
     * - Cho phép request hợp lệ tiếp tục đi tới controller xử lý nghiệp vụ.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // Đảm bảo mỗi request đều có mã tương quan để ghi log thống nhất.
        String corrId = request.getHeader("X-Correlation-Id");
        if (corrId == null || corrId.isBlank()) {
            corrId = UUID.randomUUID().toString();
        }
        MDC.put("correlationId", corrId);
        response.setHeader("X-Correlation-Id", corrId);

        try {
            if (enforceToken && !laDuongDanBoQua(request)) {
                String actual = request.getHeader("X-Gateway-Token");
                // So sánh hằng thời gian giúp hạn chế các kiểu tấn công dò mã dựa trên thời gian.
                if (actual == null || !MessageDigest.isEqual(
                        expectedGatewayToken.getBytes(StandardCharsets.UTF_8),
                        actual.getBytes(StandardCharsets.UTF_8))) {
                    // Trả 403 JSON để client biết request không đi qua API Gateway hợp lệ.
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write("{\"status\":403,\"code\":\"DIRECT_ACCESS_FORBIDDEN\",\"message\":\"Yeu cau phai di qua API Gateway\"}");
                    return;
                }
            }
            // Chuyển request đã được kiểm tra sang bộ lọc hoặc controller tiếp theo.
            filterChain.doFilter(request, response);
        } finally {
            // Dọn mã tương quan khỏi MDC để tránh rò rỉ sang request xử lý tiếp theo.
            MDC.remove("correlationId");
        }
    }

    /**
     * Kiểm tra đường dẫn không cần mã gateway:
     * - OPTIONS: request kiểm tra CORS trước khi gọi API chính.
     * - internal, actuator, Swagger UI và API Docs: các endpoint nội bộ/tài liệu.
     */
    private boolean laDuongDanBoQua(HttpServletRequest req) {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String uri = req.getRequestURI();
        return uri.startsWith("/internal/")
                || uri.startsWith("/actuator")
                || uri.startsWith("/swagger-ui")
                || uri.startsWith("/v3/api-docs");
    }
}
