package ru.yandex.practicum.collector.mapper;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.collector.handler.sensor.SensorEventHandler;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto.PayloadCase;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class SensorEventMapper {
    private final Map<PayloadCase, SensorEventHandler> handlers;

    public SensorEventMapper(List<SensorEventHandler> handlers) {
        this.handlers = handlers.stream()
                .collect(Collectors.toUnmodifiableMap(SensorEventHandler::getMessageType, Function.identity()));
    }

    public SensorEventAvro toAvro(SensorEventProto event) {
        var handler = handlers.get(event.getPayloadCase());
        if (handler == null) {
            throw new IllegalArgumentException("Missing sensor event payload");
        }
        return new SensorEventAvro(EventFields.id(event.getId()), EventFields.id(event.getHubId()),
                EventFields.timestamp(event.hasTimestamp() ? event.getTimestamp() : null), handler.handle(event));
    }
}
