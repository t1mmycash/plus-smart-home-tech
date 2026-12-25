package ru.yandex.practicum.analyzer.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ru.yandex.practicum.analyzer.model.Condition;
import ru.yandex.practicum.kafka.telemetry.event.*;

import java.time.Instant;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro.*;
import static ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro.*;

class ConditionEvaluatorTest {
    private final ConditionEvaluator evaluator = new ConditionEvaluator();

    static Stream<Arguments> readings() {
        var climate = new ClimateSensorAvro(-5, 48, 1200);
        return Stream.of(
                Arguments.of(TEMPERATURE, climate, -5),
                Arguments.of(TEMPERATURE, new TemperatureSensorAvro(20, 68), 20),
                Arguments.of(HUMIDITY, climate, 48),
                Arguments.of(CO2LEVEL, climate, 1200),
                Arguments.of(LUMINOSITY, new LightSensorAvro(80, 320), 320),
                Arguments.of(MOTION, new MotionSensorAvro(80, true, 4), 1),
                Arguments.of(MOTION, new MotionSensorAvro(80, false, 4), 0),
                Arguments.of(SWITCH, new SwitchSensorAvro(false), 0),
                Arguments.of(SWITCH, new SwitchSensorAvro(true), 1));
    }

    @ParameterizedTest
    @MethodSource("readings")
    void comparesOnlyRequestedReading(ConditionTypeAvro type, Object data, int value) {
        var state = new SensorStateAvro(Instant.EPOCH, data);
        assertTrue(evaluator.matches(new Condition(type, EQUALS, value), state));
        assertFalse(evaluator.matches(new Condition(type, EQUALS, value + 1), state));
        assertTrue(evaluator.matches(new Condition(type, LOWER_THAN, value + 1), state));
        assertTrue(evaluator.matches(new Condition(type, GREATER_THAN, value - 1), state));
        assertFalse(evaluator.matches(new Condition(type, LOWER_THAN, value), state));
        assertFalse(evaluator.matches(new Condition(type, GREATER_THAN, value), state));
    }

    @Test
    void incompleteOrIncompatibleDataCannotMatch() {
        var state = new SensorStateAvro(Instant.EPOCH, new SwitchSensorAvro(false));
        assertFalse(evaluator.matches(new Condition(MOTION, EQUALS, 0), state));
        assertFalse(evaluator.matches(new Condition(SWITCH, EQUALS, null), state));
        assertFalse(evaluator.matches(new Condition(SWITCH, EQUALS, 0), null));
    }
}
