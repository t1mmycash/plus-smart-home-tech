package ru.yandex.practicum.analyzer.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.SpringApplication;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.yandex.practicum.analyzer.AnalyzerApp;
import ru.yandex.practicum.analyzer.repository.ActionRepository;
import ru.yandex.practicum.analyzer.repository.ConditionRepository;
import ru.yandex.practicum.analyzer.repository.ScenarioRepository;
import ru.yandex.practicum.kafka.telemetry.event.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro.*;
import static ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro.*;
import static ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro.*;

@EnabledIfEnvironmentVariable(named = "ANALYZER_TEST_DB_URL", matches = "jdbc:postgresql:.+")
class ScenarioPersistenceTest {
    private final String hub = UUID.randomUUID().toString();
    private final String climate = hub + "-climate";
    private final String lamp = hub + "-lamp";

    @Test
    void updatesAndDeletesCompleteScenarios() {
        String url = System.getenv("ANALYZER_TEST_DB_URL");
        try (var context = SpringApplication.run(AnalyzerApp.class, "--spring.datasource.url=" + url)) {
            var events = context.getBean(HubEventService.class);
            var service = context.getBean(ScenarioService.class);
            var scenarios = context.getBean(ScenarioRepository.class);
            var actions = context.getBean(ActionRepository.class);
            var conditions = context.getBean(ConditionRepository.class);
            var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            transaction.executeWithoutResult(status -> {
                status.setRollbackOnly();
                long beforeActions = actions.count();
                long beforeConditions = conditions.count();
                var device = event(new DeviceAddedEventAvro(climate, DeviceTypeAvro.CLIMATE_SENSOR));
                events.handle(device);
                events.handle(device);
                events.handle(event(new DeviceAddedEventAvro(lamp, DeviceTypeAvro.SWITCH_SENSOR)));
                var rules = List.of(new ScenarioConditionAvro(climate, TEMPERATURE, LOWER_THAN, 18),
                        new ScenarioConditionAvro(climate, HUMIDITY, GREATER_THAN, 30));
                var added = event(new ScenarioAddedEventAvro("comfort", rules,
                        List.of(new DeviceActionAvro(lamp, ACTIVATE, null))));
                events.handle(added);
                events.handle(added);
                assertEquals(1, scenarios.findByHubIdOrderById(hub).size());
                assertEquals(beforeConditions + 2, conditions.count());
                assertEquals(beforeActions + 1, actions.count());
                assertTrue(service.evaluate(snapshot(hub, 30)).isEmpty());
                assertTrue(service.evaluate(snapshot("other-" + hub, 50)).isEmpty());
                assertEquals(1, service.evaluate(snapshot(hub, 50)).size());

                events.handle(event(new ScenarioAddedEventAvro("comfort", rules,
                        List.of(new DeviceActionAvro(lamp, SET_VALUE, 0)))));
                assertEquals(0, service.evaluate(snapshot(hub, 50)).getFirst().action().getValue());
                events.handle(event(new ScenarioRemovedEventAvro("comfort")));
                events.handle(event(new ScenarioRemovedEventAvro("comfort")));
                assertTrue(service.evaluate(snapshot(hub, 50)).isEmpty());
                events.handle(added);
                events.handle(event(new DeviceRemovedEventAvro(climate)));
                events.handle(event(new DeviceRemovedEventAvro(climate)));
                assertTrue(scenarios.findByHubIdOrderById(hub).isEmpty());
                assertEquals(beforeActions, actions.count());
                assertEquals(beforeConditions, conditions.count());
            });
        }
    }

    private HubEventAvro event(Object payload) {
        return new HubEventAvro(hub, Instant.now(), payload);
    }

    private SensorsSnapshotAvro snapshot(String id, int humidity) {
        var state = new SensorStateAvro(Instant.EPOCH, new ClimateSensorAvro(17, humidity, 900));
        return new SensorsSnapshotAvro(id, Instant.EPOCH, Map.of(climate, state));
    }
}
