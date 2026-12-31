package ru.yandex.practicum.gateway.security;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpHeaders.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=classpath:/api-gateway.yml",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "WEB_UI_ORIGIN=http://localhost:8443"
})
class GatewaySecurityConfigTest {
    private static final String ORIGIN_URL = "http://localhost:8443";
    private static final AtomicInteger calls = new AtomicInteger();
    private static final DisposableServer backend = HttpServer.create().host("127.0.0.1").port(0)
            .handle((request, response) -> {
                calls.incrementAndGet();
                if (request.requestHeaders().contains(AUTHORIZATION)) {
                    return response.status(400).send();
                }
                return response.header("X-Backend-Path", request.fullPath()).status(200).send();
            }).bindNow();

    @Autowired
    private WebTestClient client;

    @DynamicPropertySource
    static void registerBackend(DynamicPropertyRegistry registry) {
        for (String service : List.of("product-service", "inventory-service", "order-service")) {
            registry.add("spring.cloud.discovery.client.simple.instances." + service + "[0].uri",
                    () -> "http://127.0.0.1:" + backend.port());
        }
    }

    @BeforeEach
    void resetCalls() {
        calls.set(0);
    }

    @AfterAll
    static void stopBackend() {
        backend.disposeNow();
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/products, -, 200",
            "GET, /api/categories/1, -, 200",
            "GET, /api/inventory/1, -, 200",
            "GET, /product-service/swagger-ui/index.html, -, 200",
            "GET, /order-service/v3/api-docs, -, 200",
            "GET, /inventory-service/swagger-ui.html, -, 200",
            "POST, /api/orders, -, 401",
            "POST, /api/orders, ivan, 200",
            "POST, /api/orders, anna, 200",
            "GET, /api/orders/by-email?email=i@example.org, ivan, 200",
            "GET, /api/orders/42, ivan, 200",
            "GET, /api/orders/42, -, 401",
            "GET, /api/orders, ivan, 403",
            "GET, /api/orders, anna, 200",
            "PUT, /api/products/1, ivan, 403",
            "PUT, /api/products/1, anna, 200",
            "PATCH, /api/categories/1, ivan, 403",
            "PATCH, /api/categories/1, anna, 200",
            "DELETE, /api/inventory/1, ivan, 403",
            "DELETE, /api/inventory/1, anna, 200",
            "POST, /api/products, anna, 200",
            "GET, /api/unknown, anna, 403",
            "GET, /api/orders/unknown, anna, 403",
            "GET, /api/orders/1/details, anna, 403",
            "DELETE, /api/orders/1, anna, 403",
            "GET, /product-service/v3/api-docs/swagger-config, -, 200",
            "GET, /unknown-service/v3/api-docs, anna, 403",
            "GET, /order-service/api/orders, anna, 403",
            "GET, /api/orders, -, 401",
            "OPTIONS, /api/orders, -, 200"
    })
    void accessMatrix(String method, String path, String login, int status) {
        var request = client.method(HttpMethod.valueOf(method)).uri(path);
        if (!login.equals("-")) {
            request.headers(headers -> headers.setBasicAuth(login, login));
        }
        var result = request.exchange().expectStatus().isEqualTo(status);
        if (status == 200) {
            String expectedPath = path.split("[?]")[0].replaceFirst("^/[^/]+-service/", "/");
            result.expectHeader().valueEquals("X-Backend-Path", expectedPath);
            assertEquals(1, calls.get());
        } else {
            assertEquals(0, calls.get());
        }
    }

    @Test
    void wrongPasswordIsRejected() {
        client.post().uri("/api/orders").headers(headers -> headers.setBasicAuth("ivan", "wrong"))
                .exchange().expectStatus().isUnauthorized();
        assertEquals(0, calls.get());
    }

    @Test
    void preflightDoesNotRequireAuthentication() {
        client.options().uri("/api/orders")
                .header(ORIGIN, ORIGIN_URL)
                .header(ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals(ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN_URL)
                .expectHeader().value(ACCESS_CONTROL_ALLOW_METHODS, value -> assertTrue(value.contains("POST")));
        assertEquals(0, calls.get());
    }
}
