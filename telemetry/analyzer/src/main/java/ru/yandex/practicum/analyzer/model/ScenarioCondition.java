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
@Table(name = "scenario_conditions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ScenarioCondition {
    @EmbeddedId
    private Key id;

    public ScenarioCondition(Long scenarioId, String sensorId, Long conditionId) {
        id = new Key(scenarioId, sensorId, conditionId);
    }

    @Embeddable
    @Getter
    @EqualsAndHashCode
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Key implements Serializable {
        private Long scenarioId;
        private String sensorId;
        private Long conditionId;
    }
}
