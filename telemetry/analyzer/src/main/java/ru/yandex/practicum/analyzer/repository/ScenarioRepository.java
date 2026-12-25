package ru.yandex.practicum.analyzer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.yandex.practicum.analyzer.model.Scenario;

import java.util.List;
import java.util.Optional;

public interface ScenarioRepository extends JpaRepository<Scenario, Long> {
    List<Scenario> findByHubIdOrderById(String hubId);

    Optional<Scenario> findByHubIdAndName(String hubId, String name);

    @Query("""
            select s from Scenario s where s.hubId = :hubId and (
                s.id in (select c.id.scenarioId from ScenarioCondition c where c.id.sensorId = :sensorId)
                or s.id in (select a.id.scenarioId from ScenarioAction a where a.id.sensorId = :sensorId))
            """)
    List<Scenario> findUsingSensor(String hubId, String sensorId);
}
