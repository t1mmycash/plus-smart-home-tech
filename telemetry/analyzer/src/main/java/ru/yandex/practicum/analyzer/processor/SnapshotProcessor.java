package ru.yandex.practicum.analyzer.processor;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.analyzer.client.HubRouterClient;
import ru.yandex.practicum.analyzer.config.ConsumerFactory;
import ru.yandex.practicum.analyzer.config.KafkaProperties;
import ru.yandex.practicum.analyzer.service.ScenarioService;
import ru.yandex.practicum.kafka.deserializer.SensorsSnapshotDeserializer;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

@Component
public class SnapshotProcessor extends EventProcessor<SensorsSnapshotAvro> {
    private final ScenarioService scenarios;
    private final HubRouterClient router;

    public SnapshotProcessor(ConsumerFactory factory, KafkaProperties properties,
                             ScenarioService scenarios, HubRouterClient router) {
        super(factory, properties.snapshots(), new SensorsSnapshotDeserializer(), true);
        this.scenarios = scenarios;
        this.router = router;
    }

    @Override
    protected void handle(SensorsSnapshotAvro snapshot) {
        scenarios.evaluate(snapshot).forEach(router::send);
    }
}
