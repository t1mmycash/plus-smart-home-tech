package ru.yandex.practicum.analyzer.service;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.analyzer.model.Condition;
import ru.yandex.practicum.kafka.telemetry.event.*;

@Component
public class ConditionEvaluator {
    public boolean matches(Condition condition, SensorStateAvro state) {
        if (state == null || condition.getValue() == null) {
            return false;
        }
        Object data = state.getData();
        Integer actual = switch (condition.getType()) {
            case MOTION -> data instanceof MotionSensorAvro s ? number(s.getMotion()) : null;
            case SWITCH -> data instanceof SwitchSensorAvro s ? number(s.getState()) : null;
            case LUMINOSITY -> data instanceof LightSensorAvro s ? s.getLuminosity() : null;
            case HUMIDITY -> data instanceof ClimateSensorAvro s ? s.getHumidity() : null;
            case CO2LEVEL -> data instanceof ClimateSensorAvro s ? s.getCo2Level() : null;
            case TEMPERATURE -> switch (data) {
                case ClimateSensorAvro s -> s.getTemperatureC();
                case TemperatureSensorAvro s -> s.getTemperatureC();
                case null, default -> null;
            };
        };
        if (actual == null) {
            return false;
        }
        int expected = condition.getValue();
        return switch (condition.getOperation()) {
            case EQUALS -> actual == expected;
            case GREATER_THAN -> actual > expected;
            case LOWER_THAN -> actual < expected;
        };
    }

    private int number(boolean value) {
        return value ? 1 : 0;
    }
}
