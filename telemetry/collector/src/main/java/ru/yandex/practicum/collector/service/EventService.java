package ru.yandex.practicum.collector.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.collector.config.EventTopics;
import ru.yandex.practicum.collector.kafka.KafkaEventProducer;
import ru.yandex.practicum.collector.mapper.HubEventMapper;
import ru.yandex.practicum.collector.mapper.SensorEventMapper;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class EventService {
    private final SensorEventMapper sensorMapper;
    private final HubEventMapper hubMapper;
    private final KafkaEventProducer producer;
    private final EventTopics topics;

    public CompletableFuture<Void> collect(SensorEventProto request) {
        var event = sensorMapper.toAvro(request);
        return producer.send(topics.sensors(), event.getHubId(), event.getTimestamp(), event);
    }

    public CompletableFuture<Void> collect(HubEventProto request) {
        var event = hubMapper.toAvro(request);
        return producer.send(topics.hubs(), event.getHubId(), event.getTimestamp(), event);
    }
}
