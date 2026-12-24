package ru.yandex.practicum.collector.mapper;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.collector.handler.hub.HubEventHandler;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto.PayloadCase;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class HubEventMapper {
    private final Map<PayloadCase, HubEventHandler> handlers;

    public HubEventMapper(List<HubEventHandler> handlers) {
        this.handlers = handlers.stream()
                .collect(Collectors.toUnmodifiableMap(HubEventHandler::getMessageType, Function.identity()));
    }

    public HubEventAvro toAvro(HubEventProto event) {
        var handler = handlers.get(event.getPayloadCase());
        if (handler == null) {
            throw new IllegalArgumentException("Missing hub event payload");
        }
        return new HubEventAvro(EventFields.id(event.getHubId()),
                EventFields.timestamp(event.hasTimestamp() ? event.getTimestamp() : null), handler.handle(event));
    }
}
