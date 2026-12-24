package ru.yandex.practicum.collector.model.scenario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ScenarioCondition(
        @NotBlank String sensorId,
        @NotNull ConditionType type,
        @NotNull ConditionOperation operation,
        Integer value
) {
}
