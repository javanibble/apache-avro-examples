package com.javanibble.module_09.section_04;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.javanibble.module_09.section_02.PaymentEventMessageCodec;
import com.javanibble.module_09.section_03.VersionedSchemaStore;
import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;

import org.apache.avro.message.MissingSchemaException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.MockConsumer;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;

/**
 * Module 9.4 – Kafka sees only bytes.
 */
class PaymentEventSerdeTest {

    private static final String TOPIC = "payment-events";

    private final PaymentEventSerde serde = new PaymentEventSerde(VersionedSchemaStore.withHistory());
    private final PaymentEvent settled = PaymentEvents.settled("P-1");

    @Test
    void valueIsWrittenAsASingleObjectMessage() {
        byte[] bytes = serde.serializer().serialize(TOPIC, settled);

        assertArrayEquals(PaymentEventMessageCodec.MARKER, Arrays.copyOf(bytes, 2));
        assertEquals(settled, serde.deserializer().deserialize(TOPIC, bytes));
    }

    @Test
    void tombstoneStaysNull() {
        assertNull(serde.serializer().serialize(TOPIC, null));
        assertNull(serde.deserializer().deserialize(TOPIC, null));
    }

    @Test
    void producerSerializesEveryValueItSends() throws Exception {
        MockProducer<String, PaymentEvent> producer =
            new MockProducer<>(true, null, new StringSerializer(), serde.serializer());

        producer.send(new ProducerRecord<>(TOPIC, "P-1", settled)).get();

        assertEquals(List.of(new ProducerRecord<>(TOPIC, "P-1", settled)), producer.history());
    }

    @Test
    void serializationFailureFailsTheSend() {
        Serializer<PaymentEvent> broken = (topic, event) -> {
            throw new SerializationException("broken");
        };
        MockProducer<String, PaymentEvent> producer = new MockProducer<>(true, null, new StringSerializer(), broken);

        // The serializer runs inside send(), on the caller's thread, so send() itself throws.
        SerializationException e = assertThrows(SerializationException.class,
            () -> producer.send(new ProducerRecord<>(TOPIC, "P-1", settled)));

        assertEquals("broken", e.getMessage());
        assertTrue(producer.history().isEmpty());
    }

    @Test
    void consumerReadsOldAndNewVersions() {
        TopicPartition partition = new TopicPartition(TOPIC, 0);
        MockConsumer<String, byte[]> consumer = new MockConsumer<>("earliest");
        consumer.assign(List.of(partition));
        consumer.updateBeginningOffsets(Map.of(partition, 0L));
        byte[] oldBytes = new PaymentEventMessageCodec().encode(PaymentEvents.initiatedV1("P-0"));
        byte[] newBytes = serde.serializer().serialize(TOPIC, settled);
        consumer.addRecord(new ConsumerRecord<>(TOPIC, 0, 0L, "P-0", oldBytes));
        consumer.addRecord(new ConsumerRecord<>(TOPIC, 0, 1L, "P-1", newBytes));

        ConsumerRecords<String, byte[]> records = consumer.poll(Duration.ZERO);

        List<PaymentEvent> events = records.records(partition).stream()
            .map(record -> serde.deserializer().deserialize(TOPIC, record.value()))
            .toList();
        assertEquals(List.of("P-0", "P-1"), events.stream().map(PaymentEvent::getPaymentId).toList());
        consumer.close();
    }

    @Test
    void unreadableBytesBecomeASerializationException() {
        byte[] v1 = new PaymentEventMessageCodec().encode(PaymentEvents.initiatedV1("P-0"));
        PaymentEventSerde currentOnly = new PaymentEventSerde();

        SerializationException e = assertThrows(SerializationException.class,
            () -> currentOnly.deserializer().deserialize(TOPIC, v1));

        assertEquals("Cannot read payment event from topic payment-events", e.getMessage());
        assertInstanceOf(MissingSchemaException.class, e.getCause());
    }
}
