package ru.yandex.practicum.collector.mapper;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.collector.model.hub.DeviceAddedEvent;
import ru.yandex.practicum.collector.model.hub.DeviceRemovedEvent;
import ru.yandex.practicum.collector.model.hub.HubEvent;
import ru.yandex.practicum.collector.model.hub.ScenarioAddedEvent;
import ru.yandex.practicum.collector.model.hub.ScenarioRemovedEvent;
import ru.yandex.practicum.collector.model.scenario.DeviceAction;
import ru.yandex.practicum.collector.model.scenario.ScenarioCondition;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioRemovedEventAvro;

@Component
public class HubEventMapper {
    public HubEventAvro toAvro(HubEvent event) {
        var payload = switch (event) {
            case DeviceAddedEvent e -> new DeviceAddedEventAvro(e.getId(),
                    DeviceTypeAvro.valueOf(e.getDeviceType().name()));
            case DeviceRemovedEvent e -> new DeviceRemovedEventAvro(e.getId());
            case ScenarioAddedEvent e -> new ScenarioAddedEventAvro(e.getName(),
                    e.getConditions().stream().map(this::toCondition).toList(),
                    e.getActions().stream().map(this::toAction).toList());
            case ScenarioRemovedEvent e -> new ScenarioRemovedEventAvro(e.getName());
        };
        return new HubEventAvro(event.getHubId(), event.getTimestamp(), payload);
    }

    private ScenarioConditionAvro toCondition(ScenarioCondition condition) {
        Integer value = condition.value();
        Object comparison = switch (condition.type()) {
            case MOTION, SWITCH -> switch (value) {
                case 0 -> false;
                case 1 -> true;
                case null, default -> value;
            };
            default -> value;
        };
        return new ScenarioConditionAvro(condition.sensorId(), ConditionTypeAvro.valueOf(condition.type().name()),
                ConditionOperationAvro.valueOf(condition.operation().name()), comparison);
    }

    private DeviceActionAvro toAction(DeviceAction action) {
        return new DeviceActionAvro(action.sensorId(), ActionTypeAvro.valueOf(action.type().name()), action.value());
    }
}
