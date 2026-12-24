package ru.yandex.practicum.kafka.serializer;

import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumWriter;
import org.apache.avro.specific.SpecificRecordBase;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class AvroSerializer implements Serializer<SpecificRecordBase> {
    @Override
    public byte[] serialize(String topic, SpecificRecordBase event) {
        if (event == null) {
            return null;
        }
        try {
            var output = new ByteArrayOutputStream();
            var encoder = EncoderFactory.get().directBinaryEncoder(output, null);
            var writer = new SpecificDatumWriter<SpecificRecordBase>(event.getSchema());
            writer.write(event, encoder);
            encoder.flush();
            return output.toByteArray();
        } catch (IOException | RuntimeException e) {
            throw new SerializationException("Failed to encode " + event.getSchema().getName() + " for " + topic, e);
        }
    }
}
