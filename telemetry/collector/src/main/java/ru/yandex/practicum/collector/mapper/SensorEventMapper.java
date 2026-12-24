package ru.yandex.practicum.collector.mapper;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.collector.model.sensor.ClimateSensorEvent;
import ru.yandex.practicum.collector.model.sensor.LightSensorEvent;
import ru.yandex.practicum.collector.model.sensor.MotionSensorEvent;
import ru.yandex.practicum.collector.model.sensor.SensorEvent;
import ru.yandex.practicum.collector.model.sensor.SwitchSensorEvent;
import ru.yandex.practicum.collector.model.sensor.TemperatureSensorEvent;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;

@Component
public class SensorEventMapper {
    public SensorEventAvro toAvro(SensorEvent event) {
        var payload = switch (event) {
            case ClimateSensorEvent e -> new ClimateSensorAvro(e.getTemperatureC(), e.getHumidity(), e.getCo2Level());
            case LightSensorEvent e -> new LightSensorAvro(e.getLinkQuality(), e.getLuminosity());
            case MotionSensorEvent e -> new MotionSensorAvro(e.getLinkQuality(), e.getMotion(), e.getVoltage());
            case SwitchSensorEvent e -> new SwitchSensorAvro(e.getState());
            case TemperatureSensorEvent e -> new TemperatureSensorAvro(e.getTemperatureC(), e.getTemperatureF());
        };
        return new SensorEventAvro(event.getId(), event.getHubId(), event.getTimestamp(), payload);
    }
}
