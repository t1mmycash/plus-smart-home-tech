package ru.yandex.practicum.collector.handler.sensor;

import org.springframework.stereotype.Component;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;

@Component
public class MotionSensorEventHandler implements SensorEventHandler {
    @Override
    public SensorEventProto.PayloadCase getMessageType() {
        return SensorEventProto.PayloadCase.MOTION_SENSOR;
    }

    @Override
    public MotionSensorAvro handle(SensorEventProto event) {
        var sensor = event.getMotionSensor();
        return new MotionSensorAvro(sensor.getLinkQuality(), sensor.getMotion(), sensor.getVoltage());
    }
}
