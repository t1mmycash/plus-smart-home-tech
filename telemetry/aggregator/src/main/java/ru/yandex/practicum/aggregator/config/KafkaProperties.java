package ru.yandex.practicum.aggregator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("aggregator.kafka")
public record KafkaProperties(String groupId, String autoOffsetReset, Duration pollTimeout,
                              String sensorsTopic, String snapshotsTopic) {
}
