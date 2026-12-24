package ru.yandex.practicum.aggregator.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorStateAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;

import java.time.Instant;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class SnapshotServiceTest {
    private static final Instant TIME = Instant.parse("2026-12-24T10:00:00Z");
    private final SnapshotService service = new SnapshotService();

    static Stream<Object> readings() {
        return Stream.of(new ClimateSensorAvro(23, 45, 600), new LightSensorAvro(80, 15),
                new MotionSensorAvro(70, true, 220), new SwitchSensorAvro(false),
                new TemperatureSensorAvro(0, 32));
    }

    @ParameterizedTest
    @MethodSource("readings")
    void createsFirstSnapshotForEverySensorType(Object data) {
        var snapshot = service.updateState(new SensorEventAvro("s", "h", TIME, data)).orElseThrow();
        assertThat(snapshot.getHubId()).isEqualTo("h");
        assertThat(snapshot.getTimestamp()).isEqualTo(TIME);
        assertThat(snapshot.getSensorsState()).hasSize(1).containsEntry("s", new SensorStateAvro(TIME, data));
    }

    @Test
    void addsSensorWithoutChangingPreviousSnapshot() {
        var first = service.updateState(event("a", "h", 0, true)).orElseThrow();
        var second = service.updateState(event("b", "h", 1, false)).orElseThrow();
        assertThat(first.getSensorsState()).containsOnlyKeys("a");
        assertThat(second.getSensorsState()).containsOnlyKeys("a", "b")
                .containsEntry("a", new SensorStateAvro(TIME, new SwitchSensorAvro(true)));
        assertThat(second.getTimestamp()).isEqualTo(TIME.plusSeconds(1));
    }

    @Test
    void comparesTimeWithTheSameSensorOnly() {
        service.updateState(event("a", "h", 0, true));
        service.updateState(event("b", "h", 10, true));
        var snapshot = service.updateState(event("a", "h", 5, false)).orElseThrow();
        assertThat(snapshot.getTimestamp()).isEqualTo(TIME.plusSeconds(5));
        assertThat(snapshot.getSensorsState())
                .containsEntry("a", new SensorStateAvro(TIME.plusSeconds(5), new SwitchSensorAvro(false)))
                .containsEntry("b", new SensorStateAvro(TIME.plusSeconds(10), new SwitchSensorAvro(true)));
    }

    @Test
    void ignoresDuplicatesAndNewerIdenticalReadings() {
        service.updateState(event("s", "h", 0, true));
        assertThat(service.updateState(event("s", "h", 0, true))).isEmpty();
        assertThat(service.updateState(event("s", "h", 3, true))).isEmpty();
        var snapshot = service.updateState(event("b", "h", 4, false)).orElseThrow();
        assertThat(snapshot.getSensorsState().get("s").getTimestamp()).isEqualTo(TIME);
    }

    @Test
    void ignoresLateChange() {
        service.updateState(event("s", "h", 5, true));
        assertThat(service.updateState(event("s", "h", 4, false))).isEmpty();
        assertThat(service.updateState(event("s", "h", 6, true))).isEmpty();
    }

    @Test
    void acceptsChangedPayloadAtSameTimestamp() {
        service.updateState(event("s", "h", 1, true));
        assertThat(service.updateState(event("s", "h", 1, false))).isPresent();
    }

    @Test
    void comparesAllClimateFields() {
        service.updateState(new SensorEventAvro("s", "h", TIME, new ClimateSensorAvro(20, 32, 500)));
        var changed = new SensorEventAvro("s", "h", TIME.plusSeconds(1), new ClimateSensorAvro(20, 33, 500));
        assertThat(service.updateState(changed)).isPresent();
    }

    @Test
    void isolatesIdenticalIdsOnDifferentHubs() {
        service.updateState(event("s", "home1", 0, false));
        service.updateState(event("a", "home1", 1, true));
        var other = service.updateState(event("s", "home2", 0, true)).orElseThrow();
        assertThat(other.getSensorsState()).containsOnlyKeys("s");
        assertThat(service.updateState(event("s", "home1", 2, false))).isEmpty();
    }

    private SensorEventAvro event(String id, String hub, int seconds, boolean state) {
        return new SensorEventAvro(id, hub, TIME.plusSeconds(seconds), new SwitchSensorAvro(state));
    }
}
