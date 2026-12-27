package ru.yandex.practicum.analyzer.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.analyzer.model.*;
import ru.yandex.practicum.analyzer.repository.*;
import ru.yandex.practicum.kafka.telemetry.event.*;

import java.util.HashSet;

@Slf4j
@Service
@RequiredArgsConstructor
public class HubEventService {
    private final SensorRepository sensors;
    private final ScenarioRepository scenarios;
    private final ConditionRepository conditions;
    private final ActionRepository actions;
    private final ScenarioConditionRepository scenarioConditions;
    private final ScenarioActionRepository scenarioActions;

    @Transactional
    public void handle(HubEventAvro event) {
        String hub = event.getHubId();
        switch (event.getPayload()) {
            case DeviceAddedEventAvro device -> {
                if (!sensors.existsById(device.getId())) {
                    sensors.save(new Sensor(device.getId(), hub));
                }
            }
            case DeviceRemovedEventAvro device -> sensors.findByIdAndHubId(device.getId(), hub)
                    .ifPresent(sensor -> {
                        // Удаление части условий могло бы запустить сценарий ошибочно.
                        scenarios.findUsingSensor(hub, sensor.getId()).forEach(this::remove);
                        sensors.delete(sensor);
                    });
            case ScenarioAddedEventAvro added -> save(hub, added);
            case ScenarioRemovedEventAvro removed -> scenarios.findByHubIdAndName(hub, removed.getName())
                    .ifPresent(this::remove);
            default -> throw new IllegalArgumentException("Unknown hub event " + event.getPayload());
        }
    }

    private void save(String hub, ScenarioAddedEventAvro event) {
        var ids = new HashSet<String>();
        event.getConditions().forEach(c -> ids.add(c.getSensorId()));
        event.getActions().forEach(a -> ids.add(a.getSensorId()));
        if (!ids.isEmpty() && sensors.countByHubIdAndIdIn(hub, ids) != ids.size()) {
            log.warn("Skipping scenario {} with unregistered devices for hub {}", event.getName(), hub);
            return;
        }

        Scenario scenario = scenarios.findByHubIdAndName(hub, event.getName())
                .map(existing -> {
                    clearBindings(existing.getId());
                    return existing;
                })
                .orElseGet(() -> scenarios.save(new Scenario(hub, event.getName())));

        for (var c : event.getConditions()) {
            Integer value = switch (c.getValue()) {
                case null -> null;
                case Boolean b -> b ? 1 : 0;
                case Integer i -> i;
                default -> throw new IllegalArgumentException("Unsupported condition value");
            };
            var condition = conditions.save(new Condition(c.getType(), c.getOperation(), value));
            scenarioConditions.save(new ScenarioCondition(scenario.getId(), c.getSensorId(), condition.getId()));
        }
        for (var a : event.getActions()) {
            var action = actions.save(new Action(a.getType(), a.getValue()));
            scenarioActions.save(new ScenarioAction(scenario.getId(), a.getSensorId(), action.getId()));
        }
    }

    private void remove(Scenario scenario) {
        clearBindings(scenario.getId());
        scenarios.delete(scenario);
    }

    private void clearBindings(Long scenarioId) {
        var rules = scenarioConditions.findByIdScenarioId(scenarioId);
        var commands = scenarioActions.findByIdScenarioId(scenarioId);
        scenarioConditions.deleteAllInBatch(rules);
        scenarioActions.deleteAllInBatch(commands);
        conditions.deleteAllByIdInBatch(rules.stream().map(c -> c.getId().getConditionId()).toList());
        actions.deleteAllByIdInBatch(commands.stream().map(a -> a.getId().getActionId()).toList());
    }
}
