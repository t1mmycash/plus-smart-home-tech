package ru.yandex.practicum.analyzer.config;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ConsumerFactory {
    @Value("${spring.kafka.bootstrap-servers}")
    private String brokers;

    public <T> Consumer<String, T> create(KafkaProperties.Stream stream, Deserializer<T> deserializer) {
        return new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, brokers,
                ConsumerConfig.GROUP_ID_CONFIG, stream.groupId(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, stream.autoOffsetReset(),
                ConsumerConfig.MAX_POLL_RECORDS_CONFIG, stream.maxPollRecords(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false
        ), new StringDeserializer(), deserializer);
    }
}
