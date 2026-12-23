package ru.yandex.practicum.collector.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("collector.topics")
public record EventTopics(String sensors, String hubs) {
}
