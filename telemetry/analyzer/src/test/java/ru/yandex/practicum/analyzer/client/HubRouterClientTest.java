package ru.yandex.practicum.analyzer.client;

import com.google.protobuf.Empty;
import io.grpc.ManagedChannelBuilder;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;
import ru.yandex.practicum.analyzer.model.Action;
import ru.yandex.practicum.analyzer.service.ScenarioService.Command;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionRequest;
import ru.yandex.practicum.grpc.telemetry.hubrouter.HubRouterControllerGrpc;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;

import java.net.ServerSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HubRouterClientTest {
    @Test
    void waitsForReconnectionAndSendsCommandOnce() throws Exception {
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        var calls = new AtomicInteger();
        var server = ServerBuilder.forPort(port)
                .addService(new HubRouterControllerGrpc.HubRouterControllerImplBase() {
                    @Override
                    public void handleDeviceAction(DeviceActionRequest request, StreamObserver<Empty> response) {
                        calls.incrementAndGet();
                        response.onNext(Empty.getDefaultInstance());
                        response.onCompleted();
                    }
                }).build();
        var channel = ManagedChannelBuilder.forAddress("127.0.0.1", port).usePlaintext().build();
        try {
            var stub = HubRouterControllerGrpc.newBlockingStub(channel);
            var client = new HubRouterClient();
            ReflectionTestUtils.setField(client, "stub", stub);
            var command = new Command("home", "evening", "lamp", new Action(ActionTypeAvro.INVERSE, null));

            // Сначала сервер недоступен. Запрос должен дождаться дедлайна, а не упасть с UNAVAILABLE.
            ReflectionTestUtils.setField(client, "timeout", Duration.ofMillis(300));
            var failure = assertThrows(StatusRuntimeException.class, () -> client.send(command));
            assertEquals(Status.Code.DEADLINE_EXCEEDED, failure.getStatus().getCode());

            server.start();
            ReflectionTestUtils.setField(client, "timeout", Duration.ofSeconds(5));
            client.send(command);
            assertEquals(1, calls.get());
        } finally {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @ParameterizedTest
    @EnumSource(ActionTypeAvro.class)
    void preservesOptionalValueAndMetadata(ActionTypeAvro type) {
        boolean hasValue = type == ActionTypeAvro.SET_VALUE;
        var command = new Command("home", "evening", "lamp", new Action(type, hasValue ? 0 : null));
        var request = HubRouterClient.request(command, Instant.ofEpochSecond(50, 123));
        assertEquals("home", request.getHubId());
        assertEquals("evening", request.getScenarioName());
        assertEquals("lamp", request.getAction().getSensorId());
        assertEquals(type.name(), request.getAction().getType().name());
        assertEquals(hasValue, request.getAction().hasValue());
        assertEquals(0, request.getAction().getValue());
        assertEquals(50, request.getTimestamp().getSeconds());
        assertEquals(123, request.getTimestamp().getNanos());
    }
}
