package com.javanibble.module_09.section_05;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

import com.javanibble.payments.PaymentEvent;

import io.confluent.kafka.schemaregistry.avro.AvroSchema;
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient;
import io.confluent.kafka.schemaregistry.client.rest.exceptions.RestClientException;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroSerializer;

import org.apache.avro.Schema;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Module 9.5 – Schema Registry.
 * <p>
 * A registry enforces the contract. Confluent Schema Registry stores every
 * version of a schema under a <em>subject</em>, by default the topic name plus
 * {@code -value}, gives each schema an ID, and checks each new version against
 * the subject's compatibility policy (Module 7.7) before accepting it.
 * <p>
 * {@link KafkaAvroSerializer} writes Confluent's own format:
 * <pre>
 * 00 | 4-byte schema ID, big-endian | plain Avro binary
 * </pre>
 * That is five bytes instead of ten, and it is <em>not</em> compatible with
 * single-object encoding (Section 9.2): neither side can read the other's
 * messages. Pick one format per topic.
 * <p>
 * This publisher turns off the serializer's automatic registration, which would
 * register whatever schema a producer happens to have. Schemas are registered
 * on purpose instead, through {@link #register(Schema)}, which checks
 * compatibility first. A real registry rejects an incompatible schema itself;
 * the mock registry used in the tests doesn't, so the check here matters there.
 * <p>
 * A {@code mock://scope} URL makes the serializers use an in-memory registry,
 * shared by everything in the JVM that uses the same scope.
 */
public final class RegistryPaymentPublisher {

    public static final String TOPIC = "payment-events";
    public static final String SUBJECT = TOPIC + "-value";

    /** Thrown when a registry's compatibility check rejects a schema. */
    public static final class IncompatibleSchemaException extends Exception {

        private final List<String> problems;

        public IncompatibleSchemaException(List<String> problems) {
            super("Schema is not compatible with " + SUBJECT + ": " + problems);
            this.problems = List.copyOf(problems);
        }

        public List<String> problems() {
            return problems;
        }
    }

    private final SchemaRegistryClient registry;
    private final Producer<String, PaymentEvent> producer;

    public RegistryPaymentPublisher(SchemaRegistryClient registry, Producer<String, PaymentEvent> producer) {
        this.registry = registry;
        this.producer = producer;
    }

    /** A Confluent serializer that only uses schemas already in the registry. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Serializer<PaymentEvent> serializer(String registryUrl) {
        KafkaAvroSerializer serializer = new KafkaAvroSerializer();
        serializer.configure(Map.of("schema.registry.url", registryUrl, "auto.register.schemas", false), false);
        return (Serializer) serializer;
    }

    /** A Confluent deserializer that returns {@code PaymentEvent}s rather than generic records. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Deserializer<PaymentEvent> deserializer(String registryUrl) {
        KafkaAvroDeserializer deserializer = new KafkaAvroDeserializer();
        deserializer.configure(Map.of("schema.registry.url", registryUrl, "specific.avro.reader", true), false);
        return (Deserializer) deserializer;
    }

    /** Registers a new version of the event's schema, if the subject's policy allows it, and returns its ID. */
    public int register(Schema schema) throws IOException, RestClientException, IncompatibleSchemaException {
        AvroSchema candidate = new AvroSchema(schema);
        if (!registry.getAllSubjects().contains(SUBJECT)) {
            return registry.register(SUBJECT, candidate);
        }
        List<String> problems = registry.testCompatibilityVerbose(SUBJECT, candidate);
        if (!problems.isEmpty()) {
            throw new IncompatibleSchemaException(problems);
        }
        return registry.register(SUBJECT, candidate);
    }

    /** Publishes an event, keyed by payment, so every event for a payment goes to the same partition. */
    public Future<RecordMetadata> publish(PaymentEvent event) {
        return producer.send(new ProducerRecord<>(TOPIC, event.getPaymentId(), event));
    }
}
