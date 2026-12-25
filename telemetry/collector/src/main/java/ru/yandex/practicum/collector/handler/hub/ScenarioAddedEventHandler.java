package ru.yandex.practicum.collector.handler.hub;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.collector.mapper.EventFields;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionProto;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioConditionProto;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;

@Component
public class ScenarioAddedEventHandler implements HubEventHandler {
    @Override
    public HubEventProto.PayloadCase getMessageType() {
        return HubEventProto.PayloadCase.SCENARIO_ADDED;
    }

    @Override
    public ScenarioAddedEventAvro handle(HubEventProto event) {
        var scenario = event.getScenarioAdded();
        return new ScenarioAddedEventAvro(EventFields.scenarioName(scenario.getName()),
                scenario.getConditionList().stream().map(this::toCondition).toList(),
                scenario.getActionList().stream().map(this::toAction).toList());
    }

    private ScenarioConditionAvro toCondition(ScenarioConditionProto condition) {
        Object value = switch (condition.getValueCase()) {
            case BOOL_VALUE -> condition.getBoolValue();
            case INT_VALUE -> condition.getIntValue();
            case VALUE_NOT_SET -> null;
        };
        return new ScenarioConditionAvro(EventFields.id(condition.getSensorId()),
                ConditionTypeAvro.valueOf(condition.getType().name()),
                ConditionOperationAvro.valueOf(condition.getOperation().name()), value);
    }

    private DeviceActionAvro toAction(DeviceActionProto action) {
        return new DeviceActionAvro(EventFields.id(action.getSensorId()),
                ActionTypeAvro.valueOf(action.getType().name()), action.hasValue() ? action.getValue() : null);
    }
}
