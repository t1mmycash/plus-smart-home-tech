package ru.yandex.practicum.aggregator;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.errors.WakeupException;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.aggregator.config.KafkaProperties;
import ru.yandex.practicum.aggregator.service.SnapshotService;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class AggregationStarter {
    private final Consumer<String, SensorEventAvro> consumer;
    private final Producer<String, SpecificRecordBase> producer;
    private final SnapshotService snapshots;
    private final KafkaProperties properties;
    private final CountDownLatch closed = new CountDownLatch(1);
    private volatile boolean stopping;
    private volatile Thread pollThread;

    public void start() {
        pollThread = Thread.currentThread();
        try (producer; consumer) {
            consumer.subscribe(List.of(properties.sensorsTopic()));
            try {
                while (!stopping) {
                    var records = consumer.poll(properties.pollTimeout());
                    if (!records.isEmpty()) {
                        publishChanges(records);
                        commitBatch();
                    }
                }
            } catch (WakeupException e) {
                if (!stopping) {
                    throw e;
                }
            } finally {
                producer.flush();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing snapshots", e);
        } catch (ExecutionException | RuntimeException e) {
            log.error("Aggregation failed, stopping without advancing unconfirmed offsets", e);
            throw new IllegalStateException("Failed to aggregate sensor events", e);
        } finally {
            closed.countDown();
            log.info("Aggregation stopped");
        }
    }

    private void publishChanges(ConsumerRecords<String, SensorEventAvro> records)
            throws ExecutionException, InterruptedException {
        List<Future<RecordMetadata>> deliveries = new ArrayList<>();
        for (var record : records) {
            if (record.value() == null) {
                continue;
            }
            snapshots.updateState(record.value()).ifPresent(snapshot -> {
                var message = new ProducerRecord<String, SpecificRecordBase>(properties.snapshotsTopic(),
                        null, snapshot.getTimestamp().toEpochMilli(), snapshot.getHubId(), snapshot);
                deliveries.add(producer.send(message));
            });
        }
        for (var delivery : deliveries) {
            delivery.get();
        }
    }

    private void commitBatch() {
        try {
            consumer.commitSync();
        } catch (WakeupException e) {
            if (!stopping) {
                throw e;
            }
            // Shutdown may interrupt the commit of a fully acknowledged batch.
            consumer.commitSync();
        }
    }

    @PreDestroy
    public void stop() {
        stopping = true;
        if (pollThread == null || closed.getCount() == 0) {
            return;
        }
        consumer.wakeup();
        if (Thread.currentThread() != pollThread) {
            try {
                if (!closed.await(60, TimeUnit.SECONDS)) {
                    log.warn("Timed out waiting for Kafka clients to close");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
