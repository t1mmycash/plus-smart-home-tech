package ru.yandex.practicum.collector.mapper;

import com.google.protobuf.Timestamp;
import org.springframework.util.Assert;

import java.time.Instant;

public final class EventFields {
    private static final long MAX_PROTOBUF_SECONDS = 253_402_300_799L;

    private EventFields() {
    }

    public static String id(String value) {
        Assert.hasText(value, "Identifier must not be blank");
        return value;
    }

    public static String scenarioName(String name) {
        Assert.isTrue(!name.isBlank() && name.length() >= 3, "Scenario name must contain at least 3 characters");
        return name;
    }

    static Instant timestamp(Timestamp timestamp) {
        if (timestamp == null) {
            return Instant.now();
        }
        long seconds = timestamp.getSeconds();
        int nanos = timestamp.getNanos();
        // Kafka record timestamps must be non-negative.
        Assert.isTrue(seconds >= 0 && seconds <= MAX_PROTOBUF_SECONDS && nanos >= 0 && nanos < 1_000_000_000,
                "Invalid event timestamp");
        return Instant.ofEpochSecond(seconds, nanos);
    }
}
