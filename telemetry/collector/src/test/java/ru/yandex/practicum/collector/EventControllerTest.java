package ru.yandex.practicum.collector;

import org.apache.avro.io.DecoderFactory;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.yandex.practicum.collector.config.EventTopics;
import ru.yandex.practicum.collector.controller.EventController;
import ru.yandex.practicum.collector.kafka.KafkaEventProducer;
import ru.yandex.practicum.collector.mapper.HubEventMapper;
import ru.yandex.practicum.collector.mapper.SensorEventMapper;
import ru.yandex.practicum.collector.service.EventService;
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

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventControllerTest {
    private static final Instant TIME = Instant.parse("2024-08-06T15:11:24.157Z");
    private static final EventTopics TOPICS = new EventTopics("telemetry.sensors.v1", "telemetry.hubs.v1");
    private final AvroSerializer serializer = new AvroSerializer();
    private final MockProducer<String, SpecificRecordBase> kafka =
            new MockProducer<>(false, new StringSerializer(), serializer);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var service = new EventService(new SensorEventMapper(), new HubEventMapper(),
                new KafkaEventProducer(kafka), TOPICS);
        mvc = MockMvcBuilders.standaloneSetup(new EventController(service)).build();
    }

    @Test
    void collectsClimate() throws Exception {
        checkSensor("""
                "temperatureC":-3,"humidity":54,"co2Level":540,"type":"CLIMATE_SENSOR_EVENT"
                """, new ClimateSensorAvro(-3, 54, 540));
    }

    @Test
    void collectsLight() throws Exception {
        checkSensor("""
                "type":"LIGHT_SENSOR_EVENT","linkQuality":75,"luminosity":59
                """, new LightSensorAvro(75, 59));
    }

    @Test
    void collectsMotion() throws Exception {
        checkSensor("""
                "type":"MOTION_SENSOR_EVENT","linkQuality":75,"motion":true,"voltage":230
                """, new MotionSensorAvro(75, true, 230));
    }

    @Test
    void collectsSwitch() throws Exception {
        checkSensor("""
                "type":"SWITCH_SENSOR_EVENT","state":false
                """, new SwitchSensorAvro(false));
    }

    @Test
    void collectsTemperature() throws Exception {
        checkSensor("""
                "type":"TEMPERATURE_SENSOR_EVENT","temperatureC":0,"temperatureF":32
                """, new TemperatureSensorAvro(0, 32));
    }

    @Test
    void addsDevice() throws Exception {
        checkHub("""
                "type":"DEVICE_ADDED","id":"s","deviceType":"LIGHT_SENSOR"
                """, new DeviceAddedEventAvro("s", DeviceTypeAvro.LIGHT_SENSOR));
    }

    @Test
    void removesDevice() throws Exception {
        checkHub("""
                "type":"DEVICE_REMOVED","id":"s"
                """, new DeviceRemovedEventAvro("s"));
    }

    @Test
    void addsScenarioWithTypedValues() throws Exception {
        checkHub("""
                "type":"SCENARIO_ADDED","name":"Свет",
                "conditions":[
                    {"sensorId":"m","type":"MOTION","operation":"EQUALS","value":1},
                    {"sensorId":"l","type":"LUMINOSITY","operation":"LOWER_THAN","value":30},
                    {"sensorId":"s","type":"SWITCH","operation":"EQUALS","value":0},
                    {"sensorId":"x","type":"TEMPERATURE","operation":"GREATER_THAN"}
                ],
                "actions":[
                    {"sensorId":"lamp","type":"ACTIVATE"},
                    {"sensorId":"heater","type":"SET_VALUE","value":21}
                ]
                """, new ScenarioAddedEventAvro("Свет", List.of(
                new ScenarioConditionAvro("m", ConditionTypeAvro.MOTION, ConditionOperationAvro.EQUALS, true),
                new ScenarioConditionAvro("l", ConditionTypeAvro.LUMINOSITY, ConditionOperationAvro.LOWER_THAN, 30),
                new ScenarioConditionAvro("s", ConditionTypeAvro.SWITCH, ConditionOperationAvro.EQUALS, false),
                new ScenarioConditionAvro("x", ConditionTypeAvro.TEMPERATURE, ConditionOperationAvro.GREATER_THAN, null)
        ), List.of(new DeviceActionAvro("lamp", ActionTypeAvro.ACTIVATE, null),
                new DeviceActionAvro("heater", ActionTypeAvro.SET_VALUE, 21))));
    }

    @Test
    void removesScenario() throws Exception {
        checkHub("""
                "type":"SCENARIO_REMOVED","name":"Свет"
                """, new ScenarioRemovedEventAvro("Свет"));
    }

    @Test
    void rejectsInvalidEventsBeforePublishing() throws Exception {
        for (String body : List.of("""
                {"hubId":"h","id":"s","type":"SWITCH_SENSOR_EVENT"}
                """, """
                {"hubId":"h","id":"s","type":"UNKNOWN"}
                """, """
                {"hubId":" ","id":"s","type":"LIGHT_SENSOR_EVENT"}
                """, """
                {"hubId":"h","id":"s"}
                """)) {
            mvc.perform(post("/events/sensors").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/events/hubs").contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"SCENARIO_ADDED","name":"test","hubId":"h","conditions":[],"actions":[{"type":"ACTIVATE"}]}
                """)).andExpect(status().isBadRequest());
        mvc.perform(post("/events/hubs").contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"SCENARIO_REMOVED","name":"ab","hubId":"h"}
                """)).andExpect(status().isBadRequest());
        assertThat(kafka.history()).isEmpty();
    }

    @Test
    void suppliesMissingTimestampAndReportsKafkaFailure() throws Exception {
        var result = mvc.perform(post("/events/hubs").contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"DEVICE_REMOVED","id":"s","hubId":"h"}
                """)).andExpect(request().asyncStarted()).andReturn();
        assertThat(kafka.history().getFirst().timestamp()).isNotNull();
        kafka.errorNext(new TimeoutException("Broker unavailable"));
        mvc.perform(asyncDispatch(result)).andExpect(status().isServiceUnavailable());
    }

    private void checkSensor(String fields, SpecificRecordBase payload) throws Exception {
        check("sensors", "\"id\":\"s\"," + fields, TOPICS.sensors(), new SensorEventAvro("s", "h", TIME, payload));
    }

    private void checkHub(String fields, SpecificRecordBase payload) throws Exception {
        check("hubs", fields, TOPICS.hubs(), new HubEventAvro("h", TIME, payload));
    }

    private void check(String path, String fields, String topic, SpecificRecordBase expected) throws Exception {
        String body = """
                {"hubId":"h","timestamp":"%s",%s}
                """.formatted(TIME, fields);
        var result = mvc.perform(post("/events/" + path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(request().asyncStarted()).andReturn();
        assertThat(kafka.completeNext()).isTrue();
        mvc.perform(asyncDispatch(result)).andExpect(status().isOk());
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
