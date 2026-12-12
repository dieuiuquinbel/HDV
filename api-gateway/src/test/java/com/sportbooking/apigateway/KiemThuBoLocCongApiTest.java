package com.sportbooking.apigateway;

import com.sportbooking.apigateway.cauhinh.BoLocBaoMatVaCsrf;
import com.sportbooking.apigateway.dichvu.DichVuKiemTraToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class KiemThuBoLocCongApiTest {

    private BoLocBaoMatVaCsrf boLoc;

    @BeforeEach
    void setUp() {
        DichVuKiemTraToken tokenService = mock(DichVuKiemTraToken.class);
        boLoc = new BoLocBaoMatVaCsrf(tokenService);
    }

    @Test
    @DisplayName("Chan tuyet doi truy cap cong khai vao duong dan /internal/** (403)")
    void testChanDuongDanNoiBo() {
        MockServerHttpRequest req = MockServerHttpRequest.get("/api/v1/internal/v1/users/1/contact").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(req);
        GatewayFilterChain chain = ex -> Mono.empty();

        boLoc.filter(exchange, chain).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
        assertNotNull(exchange.getResponse().getHeaders().getFirst("X-Correlation-Id"));
    }

    @Test
    @DisplayName("Tu choi POST thay doi du lieu khi thieu CSRF token (403)")
    void testChanCsrfKhiThieuToken() {
        MockServerHttpRequest req = MockServerHttpRequest.post("/api/v1/bookings").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(req);
        GatewayFilterChain chain = ex -> Mono.empty();

        boLoc.filter(exchange, chain).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Xoa header gia mao X-User-Role va gan X-Gateway-Token + X-Correlation-Id hop le")
    void testXoaHeaderGiaMaoVaGanGatewayToken() {
        MockServerHttpRequest req = MockServerHttpRequest.post("/api/v1/bookings")
                .cookie(new HttpCookie("XSRF-TOKEN", "csrf-123"))
                .header("X-CSRF-Token", "csrf-123")
                .header("X-User-Role", "ADMIN")
                .header("X-User-Id", "1")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(req);
        AtomicReference<MockServerWebExchange> passed = new AtomicReference<>();

        boLoc.filter(exchange, ex -> {
            assertNull(ex.getRequest().getHeaders().getFirst("X-User-Role"));
            assertNull(ex.getRequest().getHeaders().getFirst("X-User-Id"));
            assertEquals("sport-gateway-verified-token-2026", ex.getRequest().getHeaders().getFirst("X-Gateway-Token"));
            assertNotNull(ex.getRequest().getHeaders().getFirst("X-Correlation-Id"));
            passed.set(exchange);
            return Mono.empty();
        }).block();

        assertNotNull(passed.get());
    }
}
