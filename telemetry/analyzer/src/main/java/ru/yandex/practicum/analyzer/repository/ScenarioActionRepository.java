package ru.yandex.practicum.analyzer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.yandex.practicum.analyzer.model.Action;
import ru.yandex.practicum.analyzer.model.ScenarioAction;

import java.util.Collection;
import java.util.List;

public interface ScenarioActionRepository extends JpaRepository<ScenarioAction, ScenarioAction.Key> {
    List<ScenarioAction> findByIdScenarioId(Long scenarioId);

    @Query("""
            select l.id.scenarioId as scenarioId, l.id.sensorId as sensorId, item as action
            from ScenarioAction l join Action item on item.id = l.id.actionId
            where l.id.scenarioId in :ids order by item.id
            """)
    List<Binding> findBindings(Collection<Long> ids);

    interface Binding {
        Long getScenarioId();

        String getSensorId();

        Action getAction();
    }
}
