package ru.yandex.practicum.analyzer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("analyzer.kafka")
public record KafkaProperties(Stream hubs, Stream snapshots) {
    public record Stream(String topic, String groupId, String autoOffsetReset,
                         int maxPollRecords, Duration pollTimeout) {
    }
}
