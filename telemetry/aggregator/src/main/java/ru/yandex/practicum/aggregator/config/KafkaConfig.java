package ru.yandex.practicum.aggregator.config;

import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.yandex.practicum.kafka.deserializer.SensorEventDeserializer;
import ru.yandex.practicum.kafka.serializer.AvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;

import java.util.Map;

@Configuration
public class KafkaConfig {
    @Bean(destroyMethod = "")
    public Consumer<String, SensorEventAvro> sensorConsumer(
            @Value("${spring.kafka.bootstrap-servers}") String brokers, KafkaProperties properties) {
        return new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, brokers,
                ConsumerConfig.GROUP_ID_CONFIG, properties.groupId(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, properties.autoOffsetReset(),
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, SensorEventDeserializer.class
        ));
    }

    @Bean(destroyMethod = "")
    public Producer<String, SpecificRecordBase> snapshotProducer(
            @Value("${spring.kafka.bootstrap-servers}") String brokers,
            @Value("${aggregator.kafka.producer.linger-ms}") int linger,
            @Value("${aggregator.kafka.producer.max-block-ms}") int maxBlock,
            @Value("${aggregator.kafka.producer.request-timeout-ms}") int requestTimeout,
            @Value("${aggregator.kafka.producer.delivery-timeout-ms}") int deliveryTimeout) {
        return new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, brokers,
                ProducerConfig.LINGER_MS_CONFIG, linger,
                ProducerConfig.MAX_BLOCK_MS_CONFIG, maxBlock,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, requestTimeout,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, deliveryTimeout
        ), new StringSerializer(), new AvroSerializer());
    }
}
