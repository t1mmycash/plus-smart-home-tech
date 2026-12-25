package ru.yandex.practicum.aggregator;

import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.kafka.deserializer.BaseAvroDeserializer;
import ru.yandex.practicum.kafka.deserializer.SensorEventDeserializer;
import ru.yandex.practicum.kafka.serializer.AvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorStateAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SensorEventDeserializerTest {
    private final AvroSerializer serializer = new AvroSerializer();
    private final SensorEventDeserializer deserializer = new SensorEventDeserializer();

    @Test
    void decodesCollectorEvent() {
        var event = new SensorEventAvro("s", "h", Instant.ofEpochMilli(1234), new MotionSensorAvro(64, true, 200));
        assertThat(deserializer.deserialize("in", serializer.serialize("in", event))).isEqualTo(event);
    }

    @Test
    void roundTripsSnapshotWithGenericReader() {
        var state = new SensorStateAvro(Instant.EPOCH, new MotionSensorAvro(64, false, 200));
        var snapshot = new SensorsSnapshotAvro("h", Instant.EPOCH, Map.of("s", state));
        var reader = new BaseAvroDeserializer<SensorsSnapshotAvro>(SensorsSnapshotAvro.getClassSchema());
        assertThat(reader.deserialize("out", serializer.serialize("out", snapshot))).isEqualTo(snapshot);
    }

    @Test
    void handlesNullValue() {
        assertThat(deserializer.deserialize("in", (byte[]) null)).isNull();
    }

    @Test
    void rejectsTruncatedRecord() {
        assertThatThrownBy(() -> deserializer.deserialize("in", new byte[]{2}))
                .isInstanceOf(SerializationException.class).hasMessageContaining("in");
    }
}
