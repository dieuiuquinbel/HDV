package com.sportbooking.apigateway.dieukhien;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import com.sportbooking.apigateway.UngDungCongApi;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.reactive.context.ReactiveWebServerApplicationContext;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

class KiemThuTaiLieuApiTest {
    private HttpServer upstream;
    private WebTestClient client;
    private int upstreamStatus = 200;

    @BeforeEach
    void setUp() throws Exception {
        upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        upstream.createContext("/v3/api-docs", exchange -> {
            byte[] body = """
                    {"openapi":"3.0.1","servers":[{"url":"http://private-service:8081"}],
                    "paths":{"/users/me":{"get":{"operationId":"me","servers":[{"url":"http://private:8081"}]}},
                    "/internal/v1/users/{id}/contact":{"get":{"operationId":"contact"}}},
                    "components":{"schemas":{"User":{"type":"object"}}}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(upstreamStatus, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        upstream.start();
        String base = "http://127.0.0.1:" + upstream.getAddress().getPort();
        client = WebTestClient.bindToController(new DieuKhienTaiLieuApi(Map.of("user", base))).build();
    }

    @Test
    void dinhTuyenTaiNguyenSwaggerQuaGatewayThucTe() {
        upstream.createContext("/swagger-ui/swagger-ui-bundle.js", exchange -> {
            byte[] body = "window.swaggerAssetLoaded = true;".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/javascript");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        String base = "http://127.0.0.1:" + upstream.getAddress().getPort();
        try (var context = new SpringApplicationBuilder(UngDungCongApi.class).run(
                "--server.port=0", "--spring.main.banner-mode=off",
                "--gateway.user-service-url=" + base, "--gateway.court-service-url=" + base,
                "--gateway.booking-service-url=" + base, "--gateway.payment-service-url=" + base,
                "--gateway.notification-service-url=" + base)) {
            int port = ((ReactiveWebServerApplicationContext) context).getWebServer().getPort();
            WebTestClient gateway = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
            gateway.get().uri("/api/v1/docs/user/swagger-ui/swagger-ui-bundle.js").exchange()
                    .expectStatus().isOk().expectBody(String.class).isEqualTo("window.swaggerAssetLoaded = true;");
            gateway.get().uri("/api/v1/docs/user/openapi").exchange().expectStatus().isOk();
            gateway.get().uri("/api/v1/docs/unknown/swagger-ui/swagger-ui-bundle.js").exchange().expectStatus().isNotFound();
            gateway.get().uri("/api/v1/docs/user/internal/v1/users/1/contact").exchange().expectStatus().is4xxClientError();
        }
    }

    @AfterEach
    void tearDown() {
        upstream.stop(0);
    }

    @Test
    void taiTaiLieuQuaGatewayVaGiuApiNoiBoRiengBiet() {
        client.get().uri("/api/v1/docs/user/openapi").exchange().expectStatus().isOk()
                .expectHeader().valueEquals("Cache-Control", "no-store")
                .expectBody()
                .jsonPath("$.servers[0].url").isEqualTo("/")
                .jsonPath("$.paths['/api/v1/users/me'].get.operationId").isEqualTo("me")
                .jsonPath("$.paths['/api/v1/users/me'].get.servers").doesNotExist()
                .jsonPath("$.paths['/internal/v1/users/{id}/contact']['x-internal']").isEqualTo(true)
                .jsonPath("$.paths['/api/v1/internal/v1/users/{id}/contact']").doesNotExist()
                .jsonPath("$.components.schemas.User.type").isEqualTo("object");
    }

    @Test
    void chiChoPhepServiceTrongDanhSachCoDinh() {
        client.get().uri("/api/v1/docs/unknown/openapi").exchange().expectStatus().isNotFound();
        client.get().uri("/api/v1/docs/unknown/swagger").exchange().expectStatus().isNotFound();
    }

    @Test
    void baoLoiRoRangKhiServiceKhongSanSang() {
        upstreamStatus = 503;
        client.get().uri("/api/v1/docs/user/openapi").exchange().expectStatus().isEqualTo(502)
                .expectBody().jsonPath("$.code").isEqualTo("API_DOCS_UNAVAILABLE");
    }

    @Test
    void swaggerSuDungTaiNguyenCungNguonKhongPhuThuocCongNoiBoHayCdn() {
        client.get().uri("/api/v1/docs/user/swagger").exchange().expectStatus().isOk()
                .expectBody(String.class).value(html -> {
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("/api/v1/docs/user/swagger-ui/swagger-ui-bundle.js"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("url: '/api/v1/docs/user/openapi'"));
                    org.junit.jupiter.api.Assertions.assertTrue(html.contains("X-CSRF-Token"));
                    org.junit.jupiter.api.Assertions.assertFalse(html.contains("private-service"));
                });
    }
}
