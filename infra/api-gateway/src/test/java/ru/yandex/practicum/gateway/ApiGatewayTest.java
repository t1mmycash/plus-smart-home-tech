package ru.yandex.practicum.gateway;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.HttpHeaders.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=classpath:/api-gateway.yml",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false"
})
class ApiGatewayTest {
    private static final AtomicInteger CALLS = new AtomicInteger();
    private static final DisposableServer BACKEND = HttpServer.create().host("127.0.0.1").port(0)
            .handle((request, response) -> response.status(CALLS.incrementAndGet() == 1 ? 503 : 200).send())
            .bindNow();

    @Autowired
    private WebTestClient client;

    @DynamicPropertySource
    static void registerBackend(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.product-service[0].uri",
                () -> "http://127.0.0.1:" + BACKEND.port());
    }

    @BeforeEach
    void resetCalls() {
        CALLS.set(0);
    }

    @AfterAll
    static void stopBackend() {
        BACKEND.disposeNow();
    }

    @Test
    void retriesTemporaryFailureForGet() {
        client.get().uri("/api/products").exchange().expectStatus().isOk();
        assertEquals(2, CALLS.get());
    }

    @Test
    void doesNotRepeatWrites() {
        client.post().uri("/api/categories")
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange().expectStatus().isEqualTo(503);
        assertEquals(1, CALLS.get());
    }

    @Test
    void handlesPreflightWithoutCallingBackend() {
        client.options().uri("/api/products")
                .header(ORIGIN, "http://localhost:8443")
                .header(ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, Authorization")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8443");
        assertEquals(0, CALLS.get());
    }

    @Test
    void rejectsUnknownOrigin() {
        client.options().uri("/api/products")
                .header(ORIGIN, "https://other.example")
                .header(ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange().expectStatus().isForbidden();
        assertEquals(0, CALLS.get());
    }

    @Test
    void doesNotProxyUnknownPaths() {
        client.get().uri("/api/unknown")
                .headers(headers -> headers.setBasicAuth("anna", "anna"))
                .exchange().expectStatus().isForbidden();
        assertEquals(0, CALLS.get());
    }
}
