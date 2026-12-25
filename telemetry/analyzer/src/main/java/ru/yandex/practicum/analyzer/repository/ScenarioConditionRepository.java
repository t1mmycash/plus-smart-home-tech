package ru.yandex.practicum.analyzer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.yandex.practicum.analyzer.model.Condition;
import ru.yandex.practicum.analyzer.model.ScenarioCondition;

import java.util.Collection;
import java.util.List;

public interface ScenarioConditionRepository extends JpaRepository<ScenarioCondition, ScenarioCondition.Key> {
    List<ScenarioCondition> findByIdScenarioId(Long scenarioId);

    @Query("""
            select l.id.scenarioId as scenarioId, l.id.sensorId as sensorId, item as condition
            from ScenarioCondition l join Condition item on item.id = l.id.conditionId
            where l.id.scenarioId in :ids order by item.id
            """)
    List<Binding> findBindings(Collection<Long> ids);

    interface Binding {
        Long getScenarioId();

        String getSensorId();

        Condition getCondition();
    }
}
