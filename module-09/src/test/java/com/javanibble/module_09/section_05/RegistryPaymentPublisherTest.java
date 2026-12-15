package com.javanibble.module_09.section_05;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.javanibble.module_09.section_02.PaymentEventMessageCodec;
import com.javanibble.module_09.section_05.RegistryPaymentPublisher.IncompatibleSchemaException;
import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;

import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient;
import io.confluent.kafka.schemaregistry.client.rest.exceptions.RestClientException;
import io.confluent.kafka.schemaregistry.testutil.MockSchemaRegistry;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.message.BadHeaderException;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Module 9.5 – a registry enforces the contract.
 */
class RegistryPaymentPublisherTest {

    private static final String SCOPE = "payments-test";
    private static final String REGISTRY_URL = "mock://" + SCOPE;

    private final PaymentEvent settled = PaymentEvents.settled("P-1");
    private SchemaRegistryClient registry;
    private Serializer<PaymentEvent> serializer;
    private RegistryPaymentPublisher publisher;

    @BeforeEach
    void startRegistry() {
        registry = MockSchemaRegistry.getClientForScope(SCOPE);
        serializer = RegistryPaymentPublisher.serializer(REGISTRY_URL);
        publisher = new RegistryPaymentPublisher(registry,
            new MockProducer<>(true, null, new StringSerializer(), serializer));
    }

    @AfterEach
    void dropRegistry() {
        MockSchemaRegistry.dropScope(SCOPE);
    }

    /** The current schema with one field changed: an incompatible version 3. */
    private static Schema amountAsText() {
        return SchemaParser.parseSingle(PaymentEvent.getClassSchema().toString()
            .replace("{\"name\":\"amountInCents\",\"type\":\"long\"}", "{\"name\":\"amountInCents\",\"type\":\"string\"}"));
    }

    @Test
    void messageIsAZeroByteASchemaIdAndTheData() throws Exception {
        int id = publisher.register(PaymentEvent.getClassSchema());

        byte[] bytes = serializer.serialize(RegistryPaymentPublisher.TOPIC, settled);

        assertEquals(0, bytes[0]);
        assertEquals(id, ByteBuffer.wrap(bytes, 1, 4).getInt());
        byte[] plain = new PaymentEventMessageCodec().plainBinary(settled);
        assertArrayEquals(plain, Arrays.copyOfRange(bytes, 5, bytes.length));
    }

    @Test
    void schemaIsRegisteredUnderTheTopicsValueSubject() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());

        assertEquals(List.of("payment-events-value"), List.copyOf(registry.getAllSubjects()));
        assertEquals(1, registry.getLatestSchemaMetadata(RegistryPaymentPublisher.SUBJECT).getVersion());
    }

    @Test
    void publishingNeedsARegisteredSchema() {
        // Automatic registration is off, so the serializer can't find an ID, and send() throws.
        SerializationException e = assertThrows(SerializationException.class, () -> publisher.publish(settled));

        RestClientException cause = assertInstanceOf(RestClientException.class, e.getCause());
        assertEquals("Subject Not Found; error code: 40401", cause.getMessage());
    }

    @Test
    void publishedEventIsReadBackAsAPaymentEvent() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());
        publisher.publish(settled).get();

        byte[] bytes = serializer.serialize(RegistryPaymentPublisher.TOPIC, settled);

        assertEquals(settled, RegistryPaymentPublisher.deserializer(REGISTRY_URL)
            .deserialize(RegistryPaymentPublisher.TOPIC, bytes));
    }

    @Test
    void withoutSpecificReaderTheDeserializerReturnsGenericRecords() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());
        KafkaAvroDeserializer generic = new KafkaAvroDeserializer();
        generic.configure(Map.of("schema.registry.url", REGISTRY_URL), false);

        Object event = generic.deserialize(RegistryPaymentPublisher.TOPIC,
            serializer.serialize(RegistryPaymentPublisher.TOPIC, settled));

        assertInstanceOf(GenericRecord.class, event);
    }

    @Test
    void compatibleVersionGetsANewId() throws Exception {
        int first = publisher.register(PaymentEvents.V1);
        int second = publisher.register(PaymentEvent.getClassSchema());

        assertTrue(second != first);
        assertEquals(List.of(1, 2), registry.getAllVersions(RegistryPaymentPublisher.SUBJECT));
    }

    @Test
    void incompatibleVersionIsRejected() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());

        IncompatibleSchemaException e = assertThrows(IncompatibleSchemaException.class,
            () -> publisher.register(amountAsText()));

        assertTrue(e.problems().getFirst().contains("TYPE_MISMATCH"), e.problems().toString());
        assertEquals(List.of(1), registry.getAllVersions(RegistryPaymentPublisher.SUBJECT));
    }

    @Test
    void registryFormatIsNotSingleObjectEncoding() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());
        byte[] registryBytes = serializer.serialize(RegistryPaymentPublisher.TOPIC, settled);
        byte[] singleObject = new PaymentEventMessageCodec().encode(settled);

        assertThrows(BadHeaderException.class, () -> new PaymentEventMessageCodec().decode(registryBytes));
        SerializationException e = assertThrows(SerializationException.class,
            () -> RegistryPaymentPublisher.deserializer(REGISTRY_URL).deserialize(RegistryPaymentPublisher.TOPIC, singleObject));
        assertEquals("Unknown magic byte!", e.getCause().getMessage());
    }

    @Test
    void registryFormatIsSmallerThanSingleObjectEncoding() throws Exception {
        publisher.register(PaymentEvent.getClassSchema());

        int registryLength = serializer.serialize(RegistryPaymentPublisher.TOPIC, settled).length;
        int singleObjectLength = new PaymentEventMessageCodec().encode(settled).length;

        assertEquals(5, singleObjectLength - registryLength);
    }
}
