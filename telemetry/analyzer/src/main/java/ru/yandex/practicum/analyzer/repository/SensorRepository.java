package ru.yandex.practicum.analyzer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.analyzer.model.Sensor;

import java.util.Collection;
import java.util.Optional;

public interface SensorRepository extends JpaRepository<Sensor, String> {
    long countByHubIdAndIdIn(String hubId, Collection<String> ids);

    Optional<Sensor> findByIdAndHubId(String id, String hubId);
}
