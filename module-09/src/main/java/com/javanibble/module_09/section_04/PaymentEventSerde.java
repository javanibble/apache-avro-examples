package com.javanibble.module_09.section_04;

import java.io.IOException;
import java.nio.ByteBuffer;

import com.javanibble.payments.PaymentEvent;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.message.BinaryMessageDecoder;
import org.apache.avro.message.SchemaStore;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Module 9.4 – a Kafka serializer.
 * <p>
 * Kafka sees only bytes. A producer turns each key and value into bytes with a
 * {@link Serializer}, and a consumer turns them back with a {@link Deserializer}.
 * A {@link Serde} pairs the two. This one uses single-object encoding from
 * Section 9.2, and reads older versions through a {@link SchemaStore} from
 * Section 9.3.
 * <p>
 * Two Kafka conventions apply:
 * <ul>
 *   <li>A {@code null} value is a <em>tombstone</em>, which marks a key as
 *       deleted in a compacted topic. It stays {@code null} both ways.</li>
 *   <li>Failures are reported as Kafka's {@link SerializationException}, which
 *       consumers can recognise and handle, for example by skipping the record.</li>
 * </ul>
 * Tests use Kafka's {@code MockProducer} and {@code MockConsumer}, so they need
 * no broker.
 */
public final class PaymentEventSerde implements Serde<PaymentEvent> {

    private final BinaryMessageDecoder<PaymentEvent> decoder;

    /** A serde that reads only the current version. */
    public PaymentEventSerde() {
        this(PaymentEvent.getDecoder());
    }

    /** A serde that reads every version the store knows. */
    public PaymentEventSerde(SchemaStore schemas) {
        this(PaymentEvent.createDecoder(schemas));
    }

    private PaymentEventSerde(BinaryMessageDecoder<PaymentEvent> decoder) {
        this.decoder = decoder;
    }

    @Override
    public Serializer<PaymentEvent> serializer() {
        return (topic, event) -> {
            if (event == null) {
                return null;
            }
            try {
                ByteBuffer buffer = PaymentEvent.getEncoder().encode(event);
                byte[] bytes = new byte[buffer.remaining()];
                buffer.get(bytes);
                return bytes;
            } catch (IOException | AvroRuntimeException e) {
                throw new SerializationException("Cannot write payment event to topic " + topic, e);
            }
        };
    }

    @Override
    public Deserializer<PaymentEvent> deserializer() {
        return (topic, bytes) -> {
            if (bytes == null) {
                return null;
            }
            try {
                return decoder.decode(bytes);
            } catch (IOException | AvroRuntimeException e) {
                throw new SerializationException("Cannot read payment event from topic " + topic, e);
            }
        };
    }
}
