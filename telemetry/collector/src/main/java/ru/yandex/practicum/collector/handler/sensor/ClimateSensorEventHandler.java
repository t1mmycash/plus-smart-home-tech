package ru.yandex.practicum.collector.handler.sensor;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;

@Component
public class ClimateSensorEventHandler implements SensorEventHandler {
    @Override
    public SensorEventProto.PayloadCase getMessageType() {
        return SensorEventProto.PayloadCase.CLIMATE_SENSOR;
    }

    @Override
    public ClimateSensorAvro handle(SensorEventProto event) {
        var sensor = event.getClimateSensor();
        return new ClimateSensorAvro(sensor.getTemperatureC(), sensor.getHumidity(), sensor.getCo2Level());
    }
}
