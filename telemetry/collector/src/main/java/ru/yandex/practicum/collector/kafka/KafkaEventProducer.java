package ru.yandex.practicum.collector.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.KafkaException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class KafkaEventProducer {
    private final Producer<String, SpecificRecordBase> producer;

    public CompletableFuture<Void> send(String topic, String hubId, Instant timestamp, SpecificRecordBase event) {
        var record = new ProducerRecord<String, SpecificRecordBase>(topic, null, timestamp.toEpochMilli(), hubId, event);
        var result = new CompletableFuture<Void>();
        try {
            producer.send(record, (metadata, error) -> {
                if (error == null) {
                    result.complete(null);
                } else {
                    result.completeExceptionally(error);
                }
            });
        } catch (KafkaException error) {
            result.completeExceptionally(error);
        }
        return result.whenComplete((ignored, error) -> {
            if (error != null) {
                log.error("Failed to publish event for hub {} to {}", hubId, topic, error);
            }
        });
    }
}
