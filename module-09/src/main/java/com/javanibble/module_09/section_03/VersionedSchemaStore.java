package com.javanibble.module_09.section_03;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;

import org.apache.avro.Schema;
import org.apache.avro.SchemaNormalization;
import org.apache.avro.message.BinaryMessageDecoder;
import org.apache.avro.message.MissingSchemaException;
import org.apache.avro.message.SchemaStore;

/**
 * Module 9.3 – schema stores.
 * <p>
 * Readers look up the writer's schema. A {@link BinaryMessageDecoder} reads
 * the fingerprint from a message's header, then needs the schema with that
 * fingerprint, so that it can resolve it against its own (Module 7). It knows
 * its own schema already; for any other it asks its {@link SchemaStore}. If
 * nobody knows the fingerprint, it throws {@link MissingSchemaException}.
 * <p>
 * This store keeps every version of the payment event, keyed by fingerprint.
 * In production it might load them from files, a database or a schema registry.
 * Avro's {@link SchemaStore.Cache} is a ready-made in-memory store.
 */
public final class VersionedSchemaStore implements SchemaStore {

    private final Map<Long, Schema> schemas = new ConcurrentHashMap<>();

    /** A store that knows every version of the payment event so far. */
    public static VersionedSchemaStore withHistory() {
        VersionedSchemaStore store = new VersionedSchemaStore();
        store.register(PaymentEvents.V1);
        store.register(PaymentEvent.getClassSchema());
        return store;
    }

    /** Adds a schema and returns its fingerprint. */
    public long register(Schema schema) {
        long fingerprint = SchemaNormalization.parsingFingerprint64(schema);
        schemas.put(fingerprint, schema);
        return fingerprint;
    }

    @Override
    public Schema findByFingerprint(long fingerprint) {
        return schemas.get(fingerprint);
    }

    /** How many different schemas the store knows. */
    public int size() {
        return schemas.size();
    }

    /** A decoder that reads any known version into the current {@code PaymentEvent}. */
    public BinaryMessageDecoder<PaymentEvent> decoder() {
        return PaymentEvent.createDecoder(this);
    }
}
