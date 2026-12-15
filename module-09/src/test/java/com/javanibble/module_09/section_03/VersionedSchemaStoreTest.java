package com.javanibble.module_09.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import com.javanibble.module_09.section_02.PaymentEventMessageCodec;
import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;
import com.javanibble.payments.PaymentEventType;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.message.MissingSchemaException;
import org.junit.jupiter.api.Test;

/**
 * Module 9.3 – readers look up the writer's schema.
 */
class VersionedSchemaStoreTest {

    private final PaymentEventMessageCodec codec = new PaymentEventMessageCodec();
    private final byte[] v1Message = codec.encode(PaymentEvents.initiatedV1("P-0"));

    @Test
    void storeFindsSchemasByFingerprint() {
        VersionedSchemaStore store = new VersionedSchemaStore();

        long fingerprint = store.register(PaymentEvents.V1);

        assertSame(PaymentEvents.V1, store.findByFingerprint(fingerprint));
        assertNull(store.findByFingerprint(fingerprint + 1));
    }

    @Test
    void oldMessageIsReadIntoTheCurrentClass() throws IOException {
        PaymentEvent upgraded = VersionedSchemaStore.withHistory().decoder().decode(v1Message);

        assertEquals("P-0", upgraded.getPaymentId());
        assertEquals(PaymentEventType.INITIATED, upgraded.getType());
        assertNull(upgraded.getReason(), "version 1 had no reason; the default fills it");
    }

    @Test
    void unknownVersionIsReportedByFingerprint() {
        VersionedSchemaStore empty = new VersionedSchemaStore();

        MissingSchemaException e = assertThrows(MissingSchemaException.class, () -> empty.decoder().decode(v1Message));

        assertEquals("Cannot resolve schema for fingerprint: " + PaymentEventMessageCodec.fingerprintOf(v1Message),
            e.getMessage());
    }

    @Test
    void decoderAlwaysKnowsItsOwnSchema() throws IOException {
        PaymentEvent settled = PaymentEvents.settled("P-1");

        assertEquals(settled, new VersionedSchemaStore().decoder().decode(codec.encode(settled)));
    }

    @Test
    void schemasWithTheSameCanonicalFormShareAnEntry() {
        VersionedSchemaStore store = VersionedSchemaStore.withHistory();

        store.register(PaymentEvents.load("/schemas/fingerprints/payment-event-annotated.avsc"));

        assertEquals(2, store.size());
    }

    @Test
    void knownButIncompatibleSchemaStillFails() {
        // The store can only supply the writer's schema; resolution rules (Module 7) still apply.
        Schema textAmount = SchemaParser.parseSingle(PaymentEvents.V1.toString()
            .replace("{\"name\":\"amountInCents\",\"type\":\"long\"}", "{\"name\":\"amountInCents\",\"type\":\"string\"}"));
        GenericRecord event = PaymentEvents.initiatedV1("P-9");
        GenericRecord withTextAmount = new GenericData.Record(textAmount);
        textAmount.getFields().forEach(field -> withTextAmount.put(field.name(), event.get(field.name())));
        withTextAmount.put("type", new GenericData.EnumSymbol(textAmount.getField("type").schema(), "INITIATED"));
        withTextAmount.put("amountInCents", "5.00");
        VersionedSchemaStore store = VersionedSchemaStore.withHistory();
        store.register(textAmount);

        byte[] message = codec.encode(withTextAmount);

        assertThrows(AvroTypeException.class, () -> store.decoder().decode(message));
    }
}
