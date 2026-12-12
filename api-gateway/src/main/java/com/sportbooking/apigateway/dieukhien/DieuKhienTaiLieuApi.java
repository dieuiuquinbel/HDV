package com.sportbooking.apigateway.dieukhien;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/docs")
public class DieuKhienTaiLieuApi {
    private final Map<String, String> services;
    private final WebClient client = WebClient.builder().codecs(c ->
            c.defaultCodecs().maxInMemorySize(4 * 1024 * 1024)).build();

    public DieuKhienTaiLieuApi(@Qualifier("diaChiDichVuTaiLieu") Map<String, String> services) {
        this.services = Map.copyOf(services);
    }

    @GetMapping(value = "/{service}/openapi", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<Map<String, Object>>> openapi(@PathVariable String service) {
        String url = diaChiHopLe(service);
        return client.get().uri(url + "/v3/api-docs")
                .retrieve().bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .timeout(Duration.ofSeconds(8))
                .map(DieuKhienTaiLieuApi::chuanHoaTaiLieu)
                .map(doc -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(doc))
                .onErrorResume(ex -> Mono.just(ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .cacheControl(CacheControl.noStore()).body(Map.<String, Object>of(
                                "code", "API_DOCS_UNAVAILABLE",
                                "message", "Chưa tải được tài liệu " + service + "-service. Kiểm tra service đang chạy rồi thử lại."))));
    }

    // Hien thi dung URL qua Gateway trong Swagger, ca khi chay Docker.
    // API noi bo van duoc liet ke de tra cuu, khong duoc mo dinh tuyen cong khai.
    static Map<String, Object> chuanHoaTaiLieu(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>(source);
        result.put("servers", List.of(Map.of("url", "/", "description", "API Gateway")));
        Map<String, Object> paths = new LinkedHashMap<>();
        if (source.get("paths") instanceof Map<?, ?> originalPaths) {
            originalPaths.forEach((key, value) -> {
                String path = key.toString();
                if (!path.startsWith("/")) return;
                boolean internal = path.startsWith("/internal/");
                String publicPath = internal || path.startsWith("/api/v1/") ? path : "/api/v1" + path;
                if (value instanceof Map<?, ?> originalItem) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    originalItem.forEach((k, v) -> {
                        if (!"servers".equals(k.toString())) item.put(k.toString(), v);
                    });
                    // Khong de server URL cap operation ghi de dia chi Gateway.
                    for (String method : List.of("get", "post", "put", "patch", "delete", "head", "options", "trace")) {
                        if (item.get(method) instanceof Map<?, ?> operation) {
                            Map<String, Object> normalized = new LinkedHashMap<>();
                            operation.forEach((k, v) -> {
                                if (!"servers".equals(k.toString())) normalized.put(k.toString(), v);
                            });
                            item.put(method, normalized);
                        }
                    }
                    item.put("x-internal", internal);
                    paths.put(publicPath, item);
                }
            });
        }
        result.put("paths", paths);
        return result;
    }

    @GetMapping(value = "/{service}/swagger", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> swagger(@PathVariable String service) {
        diaChiHopLe(service);
        String prefix = "/api/v1/docs/" + service;
        String html = """
                <!doctype html>
                <html lang="vi"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>ESportKing · %s-service API</title>
                <link rel="stylesheet" href="%s/swagger-ui/swagger-ui.css">
                <style>body{margin:0;background:#fafafa}.docs-nav{padding:16px 24px;background:#fff;border-bottom:1px solid #ddd;font:14px system-ui}.docs-nav a{color:#be123c;margin-right:20px}.swagger-ui .topbar{display:none}</style>
                </head><body><nav class="docs-nav"><a href="/api-docs?service=%s">Danh sách API</a><strong>%s-service</strong></nav>
                <div id="swagger-ui"></div>
                <script src="%s/swagger-ui/swagger-ui-bundle.js"></script>
                <script>
                window.ui = SwaggerUIBundle({
                  url: '%s/openapi', dom_id: '#swagger-ui', deepLinking: true,
                  presets: [SwaggerUIBundle.presets.apis], layout: 'BaseLayout',
                  validatorUrl: null, withCredentials: true,
                  requestInterceptor: async function(request) {
                    request.credentials = 'include';
                    if (['POST','PUT','PATCH','DELETE'].includes((request.method || '').toUpperCase())) {
                      let token = document.cookie.split('; ').find(x => x.startsWith('XSRF-TOKEN='));
                      token = token ? token.substring('XSRF-TOKEN='.length) : null;
                      if (!token) {
                        const response = await fetch('/api/v1/auth/csrf', {credentials:'include'});
                        if (!response.ok) throw new Error('Không lấy được mã CSRF. Vui lòng đăng nhập lại.');
                        token = (await response.json()).token;
                      }
                      request.headers['X-CSRF-Token'] = token;
                    }
                    return request;
                  }
                });
                </script></body></html>
                """.formatted(service, prefix, service, service, prefix, prefix);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(html);
    }

    private String diaChiHopLe(String service) {
        String url = services.get(service);
        if (url == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Service không tồn tại");
        return url.replaceAll("/+$", "");
    }
}
