package com.sportbooking.apigateway.cauhinh;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class CauHinhTaiLieuApi {

    @Bean("diaChiDichVuTaiLieu")
    public Map<String, String> diaChiDichVuTaiLieu(
            @Value("${gateway.user-service-url}") String user,
            @Value("${gateway.court-service-url}") String court,
            @Value("${gateway.booking-service-url}") String booking,
            @Value("${gateway.payment-service-url}") String payment,
            @Value("${gateway.notification-service-url}") String notification) {
        Map<String, String> services = new LinkedHashMap<>();
        services.put("user", user);
        services.put("court", court);
        services.put("booking", booking);
        services.put("payment", payment);
        services.put("notification", notification);
        return Map.copyOf(services);
    }

    // Chi proxy tai nguyen Swagger GET, khong mo cong truy cap API noi bo.
    @Bean
    public RouteLocator taiLieuApiRoutes(RouteLocatorBuilder builder,
            @Qualifier("diaChiDichVuTaiLieu") Map<String, String> services) {
        var routes = builder.routes();
        services.forEach((id, url) -> routes.route("swagger-assets-" + id, r -> r
                .method(HttpMethod.GET).and().path("/api/v1/docs/" + id + "/swagger-ui/**")
                .filters(f -> f.stripPrefix(4))
                .uri(url)));
        return routes.build();
    }
}
