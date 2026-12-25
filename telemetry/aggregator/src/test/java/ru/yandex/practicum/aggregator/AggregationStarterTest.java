package ru.yandex.practicum.aggregator;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.MockConsumer;
import org.apache.kafka.clients.consumer.OffsetResetStrategy;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.aggregator.config.KafkaProperties;
import ru.yandex.practicum.aggregator.service.SnapshotService;
import ru.yandex.practicum.kafka.serializer.AvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorsSnapshotAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AggregationStarterTest {
    private static final KafkaProperties CONFIG = new KafkaProperties("test", "earliest",
            Duration.ofMillis(10), "sensors", "snapshots");
    private static final TopicPartition PARTITION = new TopicPartition(CONFIG.sensorsTopic(), 0);
    private final TrackingConsumer consumer = new TrackingConsumer();
    private final MockProducer<String, SpecificRecordBase> producer =
            new MockProducer<>(true, new StringSerializer(), new AvroSerializer());
    private final AggregationStarter starter = new AggregationStarter(consumer, producer, new SnapshotService(), CONFIG);

    @Test
    void publishesOnlyChangesAndCommitsEntireBatch() {
        batch(false, false, true);
        consumer.schedulePollTask(starter::stop);
        starter.start();

        assertThat(consumer.committedOffset).isEqualTo(3);
        assertThat(producer.history()).hasSize(2);
        var first = producer.history().getFirst();
        var last = producer.history().getLast();
        assertThat(first.key()).isEqualTo("h");
        assertThat(first.topic()).isEqualTo(CONFIG.snapshotsTopic());
        assertThat(first.timestamp()).isZero();
        assertThat(last.timestamp()).isEqualTo(2000L);
        assertThat(((SensorsSnapshotAvro) first.value()).getSensorsState().get("s").getData())
                .isEqualTo(new SwitchSensorAvro(false));
        assertThat(((SensorsSnapshotAvro) last.value()).getSensorsState().get("s").getData())
                .isEqualTo(new SwitchSensorAvro(true));
        assertThat(consumer.closed()).isTrue();
        assertThat(producer.closed()).isTrue();
        assertThat(producer.flushed()).isTrue();
    }

    @Test
    void commitsEvenWhenWholeBatchIsIgnored() {
        batch(true);
        consumer.schedulePollTask(() -> addEvent(1, true));
        consumer.schedulePollTask(starter::stop);
        starter.start();
        assertThat(producer.history()).hasSize(1);
        assertThat(consumer.committedOffset).isEqualTo(2);
    }

    @Test
    void doesNotCommitBatchWhenAsyncSendFails() {
        var failingProducer = new MockProducer<String, SpecificRecordBase>(false,
                new StringSerializer(), new AvroSerializer()) {
            @Override
            public synchronized Future<RecordMetadata> send(ProducerRecord<String, SpecificRecordBase> record,
                                                             Callback callback) {
                var result = super.send(record, callback);
                errorNext(new TimeoutException("Broker unavailable"));
                return result;
            }
        };
        var failingStarter = new AggregationStarter(consumer, failingProducer, new SnapshotService(), CONFIG);
        batch(false);
        consumer.schedulePollTask(failingStarter::stop);
        assertThatThrownBy(failingStarter::start).isInstanceOf(IllegalStateException.class)
                .hasRootCauseInstanceOf(TimeoutException.class);
        assertThat(consumer.committedOffset).isEqualTo(-1);
        assertThat(consumer.closed()).isTrue();
        assertThat(failingProducer.closed()).isTrue();
    }

    @Test
    void keepsPreviousCommitWhenNextBatchFails() {
        batch(true);
        consumer.schedulePollTask(() -> {
            producer.sendException = new TimeoutException("Broker unavailable");
            addEvent(1, false);
        });
        consumer.schedulePollTask(starter::stop);
        assertThatThrownBy(starter::start).hasCauseInstanceOf(TimeoutException.class);
        assertThat(consumer.committedOffset).isEqualTo(1);
    }

    @Test
    void shutsDownDuringIdlePoll() {
        consumer.schedulePollTask(starter::stop);
        starter.start();
        assertThat(consumer.closed()).isTrue();
        assertThat(producer.closed()).isTrue();
        assertThat(consumer.committedOffset).isEqualTo(-1);
    }

    private void batch(boolean... states) {
        consumer.schedulePollTask(() -> {
            consumer.rebalance(List.of(PARTITION));
            consumer.updateBeginningOffsets(Map.of(PARTITION, 0L));
            for (int i = 0; i < states.length; i++) {
                addEvent(i, states[i]);
            }
        });
    }

    private void addEvent(long offset, boolean state) {
        var event = new SensorEventAvro("s", "h", Instant.ofEpochSecond(offset), new SwitchSensorAvro(state));
        consumer.addRecord(new ConsumerRecord<>(PARTITION.topic(), PARTITION.partition(), offset, "h", event));
    }

    private static class TrackingConsumer extends MockConsumer<String, SensorEventAvro> {
        private long committedOffset = -1;

        TrackingConsumer() {
            super(OffsetResetStrategy.EARLIEST);
        }

        @Override
        public void commitSync() {
            super.commitSync();
            committedOffset = position(PARTITION);
        }
    }
}
