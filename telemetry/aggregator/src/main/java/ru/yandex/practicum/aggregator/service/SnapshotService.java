package ru.yandex.practicum.aggregator.service;

import org.springframework.stereotype.Service;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorStateAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class SnapshotService {
    private final Map<String, SensorsSnapshotAvro> snapshots = new HashMap<>();

    public Optional<SensorsSnapshotAvro> updateState(SensorEventAvro event) {
        var current = snapshots.get(event.getHubId());
        var previous = current == null ? null : current.getSensorsState().get(event.getId());
        if (previous != null && (previous.getTimestamp().isAfter(event.getTimestamp())
                || previous.getData().equals(event.getPayload()))) {
            return Optional.empty();
        }

        // A later event in the same batch must not change an earlier snapshot.
        Map<String, SensorStateAvro> states = current == null
                ? new HashMap<>() : new HashMap<>(current.getSensorsState());
        states.put(event.getId(), new SensorStateAvro(event.getTimestamp(), event.getPayload()));
        var snapshot = new SensorsSnapshotAvro(event.getHubId(), event.getTimestamp(), states);
        snapshots.put(event.getHubId(), snapshot);
        return Optional.of(snapshot);
    }
}
