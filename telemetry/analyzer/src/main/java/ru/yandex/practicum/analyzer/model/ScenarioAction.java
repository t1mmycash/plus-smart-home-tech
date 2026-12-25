package ru.yandex.practicum.analyzer.model;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Entity
@Table(name = "scenario_actions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScenarioAction {
    @EmbeddedId
    private Key id;

    public ScenarioAction(Long scenarioId, String sensorId, Long actionId) {
        id = new Key(scenarioId, sensorId, actionId);
    }

    @Embeddable
    @Getter
    @EqualsAndHashCode
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Key implements Serializable {
        private Long scenarioId;
        private String sensorId;
        private Long actionId;
    }
}
