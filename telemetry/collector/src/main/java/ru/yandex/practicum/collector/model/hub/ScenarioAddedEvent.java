package ru.yandex.practicum.collector.model.hub;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import ru.yandex.practicum.collector.model.scenario.DeviceAction;
import ru.yandex.practicum.collector.model.scenario.ScenarioCondition;

import java.util.List;

@Getter
@Setter
public final class ScenarioAddedEvent extends HubEvent {
    @NotBlank
    @Size(min = 3)
    private String name;

    @NotNull
    @Valid
    private List<@NotNull ScenarioCondition> conditions;

    @NotNull
    @Valid
    private List<@NotNull DeviceAction> actions;

    @Override
    public HubEventType getType() {
        return HubEventType.SCENARIO_ADDED;
    }
}
