package ru.yandex.practicum.collector.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.KafkaException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.collector.model.hub.HubEvent;
import ru.yandex.practicum.collector.model.sensor.SensorEvent;
import ru.yandex.practicum.collector.service.EventService;

import java.util.concurrent.CompletableFuture;

@Slf4j
@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {
    private final EventService service;

    @PostMapping("/sensors")
    public CompletableFuture<Void> collectSensorEvent(@Valid @RequestBody SensorEvent event) {
        return service.collect(event);
    }

    @PostMapping("/hubs")
    public CompletableFuture<Void> collectHubEvent(@Valid @RequestBody HubEvent event) {
        return service.collect(event);
    }

    @ExceptionHandler(KafkaException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public void kafkaUnavailable(HttpServletRequest request, KafkaException exception) {
        log.warn("Returning HTTP 503 for {} {} after Kafka failure: {}",
                request.getMethod(), request.getRequestURI(), exception.getClass().getSimpleName());
    }
}
