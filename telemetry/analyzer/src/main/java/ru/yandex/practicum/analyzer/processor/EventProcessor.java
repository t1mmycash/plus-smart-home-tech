package ru.yandex.practicum.analyzer.processor;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.Deserializer;
import ru.yandex.practicum.analyzer.config.ConsumerFactory;
import ru.yandex.practicum.analyzer.config.KafkaProperties;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public abstract class EventProcessor<T> implements Runnable {
    private final ConsumerFactory factory;
    private final KafkaProperties.Stream stream;
    private final Deserializer<T> deserializer;
    private final boolean commitPerRecord;
    private final AtomicBoolean stopping = new AtomicBoolean();
    private volatile Consumer<String, T> consumer;

    protected EventProcessor(ConsumerFactory factory, KafkaProperties.Stream stream,
                             Deserializer<T> deserializer, boolean commitPerRecord) {
        this.factory = factory;
        this.stream = stream;
        this.deserializer = deserializer;
        this.commitPerRecord = commitPerRecord;
    }

    protected abstract void handle(T event);

    @Override
    public void run() {
        try (var client = factory.create(stream, deserializer)) {
            consumer = client;
            client.subscribe(List.of(stream.topic()));
            while (!stopping.get()) {
                var records = client.poll(stream.pollTimeout());
                for (var record : records) {
                    if (stopping.get()) {
                        return;
                    }
                    handle(record.value());
                    if (commitPerRecord) {
                        commit(client, record);
                    }
                }
                if (!commitPerRecord && !records.isEmpty()) {
                    client.commitSync();
                }
            }
        } catch (WakeupException e) {
            if (!stopping.get()) {
                throw e;
            }
        } catch (RuntimeException e) {
            log.error("Failed to process topic {}", stream.topic(), e);
            throw e;
        } finally {
            consumer = null;
        }
    }

    private void commit(Consumer<String, T> client, ConsumerRecord<String, T> record) {
        var partition = new TopicPartition(record.topic(), record.partition());
        client.commitSync(Map.of(partition, new OffsetAndMetadata(record.offset() + 1)));
    }

    public void stop() {
        var client = consumer;
        if (stopping.compareAndSet(false, true) && client != null) {
            client.wakeup();
        }
    }
}
