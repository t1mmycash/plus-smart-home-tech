package ru.yandex.practicum.collector;

import com.google.protobuf.Empty;
import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.yandex.practicum.collector.config.EventTopics;
import ru.yandex.practicum.collector.controller.EventController;
import ru.yandex.practicum.collector.kafka.KafkaEventProducer;
import ru.yandex.practicum.collector.mapper.HubEventMapper;
import ru.yandex.practicum.collector.mapper.SensorEventMapper;
import ru.yandex.practicum.collector.service.EventService;
import ru.yandex.practicum.grpc.telemetry.collector.CollectorControllerGrpc;
import ru.yandex.practicum.grpc.telemetry.event.ActionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.ClimateSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.ConditionOperationProto;
import ru.yandex.practicum.grpc.telemetry.event.ConditionTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceActionProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceAddedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceRemovedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.DeviceTypeProto;
import ru.yandex.practicum.grpc.telemetry.event.HubEventProto;
import ru.yandex.practicum.grpc.telemetry.event.LightSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.MotionSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioAddedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioConditionProto;
import ru.yandex.practicum.grpc.telemetry.event.ScenarioRemovedEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SensorEventProto;
import ru.yandex.practicum.grpc.telemetry.event.SwitchSensorProto;
import ru.yandex.practicum.grpc.telemetry.event.TemperatureSensorProto;
import ru.yandex.practicum.kafka.serializer.AvroSerializer;
import ru.yandex.practicum.kafka.telemetry.event.ActionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.ClimateSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionOperationAvro;
import ru.yandex.practicum.kafka.telemetry.event.ConditionTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceActionAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.DeviceTypeAvro;
import ru.yandex.practicum.kafka.telemetry.event.HubEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.LightSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.MotionSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioAddedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioConditionAvro;
import ru.yandex.practicum.kafka.telemetry.event.ScenarioRemovedEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SensorEventAvro;
import ru.yandex.practicum.kafka.telemetry.event.SwitchSensorAvro;
import ru.yandex.practicum.kafka.telemetry.event.TemperatureSensorAvro;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EventControllerTest {
    private static final Instant TIME = Instant.parse("2024-08-06T15:11:24.157Z");
    private static final Timestamp TIMESTAMP = Timestamp.newBuilder()
            .setSeconds(TIME.getEpochSecond()).setNanos(TIME.getNano()).build();
    private static final EventTopics TOPICS = new EventTopics("telemetry.sensors.v1", "telemetry.hubs.v1");
    private final AvroSerializer serializer = new AvroSerializer();
    private final MockProducer<String, SpecificRecordBase> kafka =
            new MockProducer<>(true, new StringSerializer(), serializer);
    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private Server server;
    private ManagedChannel channel;
    private CollectorControllerGrpc.CollectorControllerBlockingStub client;

    @BeforeAll
    void startServer() throws IOException {
        context.scan("ru.yandex.practicum.collector.handler", "ru.yandex.practicum.collector.mapper");
        context.registerBean(EventTopics.class, () -> TOPICS);
        context.registerBean(KafkaEventProducer.class, () -> new KafkaEventProducer(kafka));
        context.register(EventService.class, EventController.class);
        context.refresh();
        server = ServerBuilder.forPort(0).addService(context.getBean(EventController.class)).build().start();
        channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
    }

    @BeforeEach
    void setUp() {
        kafka.clear();
        kafka.sendException = null;
        client = CollectorControllerGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    @AfterAll
    void stopServer() throws InterruptedException {
        if (channel != null) {
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
        if (server != null) {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
        context.close();
        kafka.close();
    }

    @Test
    void collectsClimate() throws IOException {
        checkSensor(sensor().setClimateSensor(ClimateSensorProto.newBuilder()
                .setTemperatureC(-3).setHumidity(54).setCo2Level(540)), new ClimateSensorAvro(-3, 54, 540));
    }

    @Test
    void collectsLight() throws IOException {
        checkSensor(sensor().setLightSensor(LightSensorProto.newBuilder().setLinkQuality(75).setLuminosity(59)),
                new LightSensorAvro(75, 59));
    }

    @Test
    void collectsMotion() throws IOException {
        checkSensor(sensor().setMotionSensor(MotionSensorProto.newBuilder()
                .setLinkQuality(36).setMotion(true).setVoltage(220)), new MotionSensorAvro(36, true, 220));
    }

    @Test
    void collectsSwitch() throws IOException {
        checkSensor(sensor().setSwitchSensor(SwitchSensorProto.newBuilder().setState(false)),
                new SwitchSensorAvro(false));
    }

    @Test
    void collectsTemperature() throws IOException {
        checkSensor(sensor().setTemperatureSensor(TemperatureSensorProto.newBuilder()
                .setTemperatureC(0).setTemperatureF(32)), new TemperatureSensorAvro(0, 32));
    }

    @Test
    void addsDevice() throws IOException {
        checkHub(hub().setDeviceAdded(DeviceAddedEventProto.newBuilder()
                .setId("s").setType(DeviceTypeProto.LIGHT_SENSOR)), new DeviceAddedEventAvro("s", DeviceTypeAvro.LIGHT_SENSOR));
    }

    @Test
    void removesDevice() throws IOException {
        checkHub(hub().setDeviceRemoved(DeviceRemovedEventProto.newBuilder().setId("s")),
                new DeviceRemovedEventAvro("s"));
    }

    @Test
    void addsScenarioPreservingFalseZeroAndAbsentValues() throws IOException {
        var scenario = ScenarioAddedEventProto.newBuilder().setName("Свет")
                .addCondition(ScenarioConditionProto.newBuilder().setSensorId("s")
                        .setType(ConditionTypeProto.SWITCH).setOperation(ConditionOperationProto.EQUALS).setBoolValue(false))
                .addCondition(ScenarioConditionProto.newBuilder().setSensorId("t")
                        .setType(ConditionTypeProto.TEMPERATURE).setOperation(ConditionOperationProto.LOWER_THAN).setIntValue(0))
                .addCondition(ScenarioConditionProto.newBuilder().setSensorId("m").setType(ConditionTypeProto.MOTION))
                .addAction(DeviceActionProto.newBuilder().setSensorId("lamp").setType(ActionTypeProto.ACTIVATE))
                .addAction(DeviceActionProto.newBuilder().setSensorId("heater").setType(ActionTypeProto.SET_VALUE).setValue(0));
        checkHub(hub().setScenarioAdded(scenario), new ScenarioAddedEventAvro("Свет", List.of(
                new ScenarioConditionAvro("s", ConditionTypeAvro.SWITCH, ConditionOperationAvro.EQUALS, false),
                new ScenarioConditionAvro("t", ConditionTypeAvro.TEMPERATURE, ConditionOperationAvro.LOWER_THAN, 0),
                new ScenarioConditionAvro("m", ConditionTypeAvro.MOTION, ConditionOperationAvro.EQUALS, null)
        ), List.of(new DeviceActionAvro("lamp", ActionTypeAvro.ACTIVATE, null),
                new DeviceActionAvro("heater", ActionTypeAvro.SET_VALUE, 0))));
    }

    @Test
    void removesScenario() throws IOException {
        checkHub(hub().setScenarioRemoved(ScenarioRemovedEventProto.newBuilder().setName("Свет")),
                new ScenarioRemovedEventAvro("Свет"));
    }

    @Test
    void rejectsMissingSensorPayload() {
        invalid(() -> client.collectSensorEvent(sensor().build()));
    }

    @Test
    void rejectsMissingHubPayload() {
        invalid(() -> client.collectHubEvent(hub().build()));
    }

    @Test
    void rejectsBlankSensorId() {
        invalid(() -> client.collectSensorEvent(sensor().setId(" ")
                .setSwitchSensor(SwitchSensorProto.getDefaultInstance()).build()));
    }

    @Test
    void rejectsUnknownDeviceType() {
        invalid(() -> client.collectHubEvent(hub().setDeviceAdded(DeviceAddedEventProto.newBuilder()
                .setId("s").setTypeValue(99)).build()));
    }

    @Test
    void rejectsInvalidTimestamp() {
        invalid(() -> client.collectHubEvent(hub().setTimestamp(Timestamp.newBuilder().setNanos(-1))
                .setDeviceRemoved(DeviceRemovedEventProto.newBuilder().setId("s")).build()));
    }

    @Test
    void suppliesMissingTimestamp() {
        client.collectHubEvent(hub().clearTimestamp()
                .setDeviceRemoved(DeviceRemovedEventProto.newBuilder().setId("s")).build());
        var record = kafka.history().getFirst();
        assertThat(record.timestamp()).isPositive();
        assertThat(((HubEventAvro) record.value()).getTimestamp().toEpochMilli()).isEqualTo(record.timestamp());
    }

    @Test
    void waitsForKafkaAcknowledgementBeforeCompletingRpc() {
        try (var delayed = new MockProducer<>(false, new StringSerializer(), serializer)) {
            var service = new EventService(context.getBean(SensorEventMapper.class),
                    context.getBean(HubEventMapper.class), new KafkaEventProducer(delayed), TOPICS);
            var controller = new EventController(service);
            var responses = new ArrayList<Object>();
            var event = sensor().setSwitchSensor(SwitchSensorProto.getDefaultInstance()).build();
            controller.collectSensorEvent(event, new StreamObserver<>() {
                @Override
                public void onNext(Empty value) {
                    responses.add(value);
                }

                @Override
                public void onError(Throwable error) {
                    responses.add(error);
                }

                @Override
                public void onCompleted() {
                    responses.add(Status.OK);
                }
            });
            assertThat(responses).isEmpty();
            assertThat(delayed.completeNext()).isTrue();
            assertThat(responses).containsExactly(Empty.getDefaultInstance(), Status.OK);
        }
    }

    @Test
    void reportsUnavailableBroker() {
        kafka.sendException = new TimeoutException("Broker unavailable");
        var error = assertThrows(StatusRuntimeException.class, () -> client.collectHubEvent(hub()
                .setDeviceRemoved(DeviceRemovedEventProto.newBuilder().setId("s")).build()));
        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE);
    }

    private void invalid(Runnable call) {
        var error = assertThrows(StatusRuntimeException.class, call::run);
        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(kafka.history()).isEmpty();
    }

    private SensorEventProto.Builder sensor() {
        return SensorEventProto.newBuilder().setId("s").setHubId("h").setTimestamp(TIMESTAMP);
    }

    private HubEventProto.Builder hub() {
        return HubEventProto.newBuilder().setHubId("h").setTimestamp(TIMESTAMP);
    }

    private void checkSensor(SensorEventProto.Builder event, SpecificRecordBase payload) throws IOException {
        assertThat(client.collectSensorEvent(event.build())).isEqualTo(Empty.getDefaultInstance());
        check(TOPICS.sensors(), new SensorEventAvro("s", "h", TIME, payload));
    }

    private void checkHub(HubEventProto.Builder event, SpecificRecordBase payload) throws IOException {
        assertThat(client.collectHubEvent(event.build())).isEqualTo(Empty.getDefaultInstance());
        check(TOPICS.hubs(), new HubEventAvro("h", TIME, payload));
    }

    private void check(String topic, SpecificRecordBase expected) throws IOException {
        assertThat(kafka.history()).hasSize(1);
        var record = kafka.history().getFirst();
        assertThat(record.topic()).isEqualTo(topic);
        assertThat(record.key()).isEqualTo("h");
        assertThat(record.timestamp()).isEqualTo(TIME.toEpochMilli());
        byte[] bytes = serializer.serialize(topic, record.value());
        var decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        var decoded = new SpecificDatumReader<>(expected.getClass()).read(null, decoder);
        assertThat(decoded).isEqualTo(expected);
        assertThat(decoder.isEnd()).isTrue();
    }
}
