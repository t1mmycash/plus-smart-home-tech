package ru.yandex.practicum.analyzer.client;

import com.google.protobuf.Timestamp;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.analyzer.service.ScenarioService.Command;
import ru.yandex.practicum.grpc.telemetry.event.ActionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionRequest;
import ru.yandex.practicum.grpc.telemetry.hubrouter.HubRouterControllerGrpc.HubRouterControllerBlockingStub;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
public class HubRouterClient {
    @GrpcClient("hub-router")
    private HubRouterControllerBlockingStub stub;

    @Value("${analyzer.command-timeout}")
    private Duration timeout;

    public void send(Command command) {
        // Между запусками Hub Router канал может ещё восстанавливать соединение.
        stub.withWaitForReady()
                .withDeadlineAfter(timeout.toMillis(), TimeUnit.MILLISECONDS)
                .handleDeviceAction(request(command, Instant.now()));
    }

    static DeviceActionRequest request(Command command, Instant time) {
        var action = DeviceActionProto.newBuilder()
                .setSensorId(command.sensorId())
                .setType(ActionTypeProto.valueOf(command.action().getType().name()));
        if (command.action().getValue() != null) {
            action.setValue(command.action().getValue());
        }
        return DeviceActionRequest.newBuilder()
                .setHubId(command.hubId())
                .setScenarioName(command.scenario())
                .setAction(action)
                .setTimestamp(Timestamp.newBuilder().setSeconds(time.getEpochSecond()).setNanos(time.getNano()))
                .build();
    }
}
