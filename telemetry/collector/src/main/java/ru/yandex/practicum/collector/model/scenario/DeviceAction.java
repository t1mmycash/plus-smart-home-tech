package ru.yandex.practicum.collector.model.scenario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DeviceAction(
        @NotBlank String sensorId,
        @NotNull ActionType type,
        Integer value
) {
}
