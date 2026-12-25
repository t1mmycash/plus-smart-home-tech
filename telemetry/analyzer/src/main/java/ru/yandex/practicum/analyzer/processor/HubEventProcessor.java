package ru.yandex.practicum.analyzer.processor;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.analyzer.config.ConsumerFactory;
import ru.yandex.practicum.analyzer.config.KafkaProperties;
import ru.yandex.practicum.analyzer.service.HubEventService;
import ru.yandex.practicum.kafka.deserializer.HubEventDeserializer;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;

@Component
public class HubEventProcessor extends EventProcessor<HubEventAvro> {
    private final HubEventService service;

    public HubEventProcessor(ConsumerFactory factory, KafkaProperties properties, HubEventService service) {
        super(factory, properties.hubs(), new HubEventDeserializer(), false);
        this.service = service;
    }

    @Override
    protected void handle(HubEventAvro event) {
        service.handle(event);
    }
}
