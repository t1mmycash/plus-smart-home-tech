package ru.yandex.practicum.collector.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.collector.config.EventTopics;
import ru.yandex.practicum.collector.kafka.KafkaEventProducer;
import ru.yandex.practicum.collector.mapper.HubEventMapper;
import ru.yandex.practicum.collector.mapper.SensorEventMapper;
import ru.yandex.practicum.collector.model.hub.HubEvent;
import ru.yandex.practicum.collector.model.sensor.SensorEvent;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class EventService {
    private final SensorEventMapper sensorMapper;
    private final HubEventMapper hubMapper;
    private final KafkaEventProducer producer;
    private final EventTopics topics;

    public CompletableFuture<Void> collect(SensorEvent event) {
        return producer.send(topics.sensors(), event.getHubId(), event.getTimestamp(), sensorMapper.toAvro(event));
    }

    public CompletableFuture<Void> collect(HubEvent event) {
        return producer.send(topics.hubs(), event.getHubId(), event.getTimestamp(), hubMapper.toAvro(event));
    }
}
