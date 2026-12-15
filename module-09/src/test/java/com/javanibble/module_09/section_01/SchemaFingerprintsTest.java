package com.javanibble.module_09.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.NoSuchAlgorithmException;

import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;

import org.apache.avro.Schema;
import org.junit.jupiter.api.Test;

/**
 * Module 9.1 – a fingerprint identifies a schema.
 */
class SchemaFingerprintsTest {

    private static final Schema CURRENT = PaymentEvent.getClassSchema();

    private static Schema variant(String name) {
        return PaymentEvents.load("/schemas/fingerprints/payment-event-" + name + ".avsc");
    }

    @Test
    void canonicalFormKeepsOnlyWhatDecidesTheBytes() {
        String canonical = SchemaFingerprints.canonicalForm(CURRENT);

        assertTrue(canonical.startsWith("{\"name\":\"com.javanibble.payments.PaymentEvent\",\"type\":\"record\","));
        assertFalse(canonical.contains("doc"));
        assertFalse(canonical.contains("default"));
        assertFalse(canonical.contains("logicalType"));
        assertFalse(canonical.contains("avro.java.string"), "added by stringType String in the POM");
        assertTrue(canonical.contains("{\"name\":\"occurredAt\",\"type\":\"long\"}"));
        assertTrue(canonical.contains("{\"name\":\"reason\",\"type\":[\"null\",\"string\"]}"));
    }

    @Test
    void canonicalFormUsesFullNames() {
        assertTrue(SchemaFingerprints.canonicalForm(CURRENT)
            .contains("{\"name\":\"com.javanibble.payments.PaymentEventType\",\"type\":\"enum\""));
    }

    @Test
    void primitiveCanonicalFormIsJustTheName() {
        assertEquals("\"int\"", SchemaFingerprints.canonicalForm(Schema.create(Schema.Type.INT)));
    }

    @Test
    void docsAliasesAndDefaultsDoNotChangeTheFingerprint() {
        assertTrue(SchemaFingerprints.sameFingerprint(CURRENT, variant("annotated")));
    }

    @Test
    void fieldOrderChangesTheFingerprint() {
        // Reordering is compatible (Module 7.1), but the bytes are laid out differently.
        assertFalse(SchemaFingerprints.sameFingerprint(CURRENT, variant("reordered")));
    }

    @Test
    void everyVersionHasItsOwnFingerprint() {
        assertFalse(SchemaFingerprints.sameFingerprint(CURRENT, PaymentEvents.V1));
    }

    @Test
    void changingALogicalTypeKeepsTheFingerprint() {
        // A trap: occurredAt in microseconds would be read as milliseconds, a thousand times too late.
        assertTrue(SchemaFingerprints.sameFingerprint(CURRENT, variant("micros")));
    }

    @Test
    void fingerprintIsStable() {
        // CRC-64-AVRO of the canonical form: the same on every machine and in every language.
        assertEquals(0x1c0675421c21a178L, SchemaFingerprints.fingerprint64(CURRENT));
    }

    @Test
    void longerFingerprintsAreAvailable() throws NoSuchAlgorithmException {
        assertEquals(32, SchemaFingerprints.fingerprint("MD5", CURRENT).length());
        assertEquals(64, SchemaFingerprints.fingerprint("SHA-256", CURRENT).length());
    }

    @Test
    void unknownAlgorithmIsRejected() {
        assertThrows(NoSuchAlgorithmException.class, () -> SchemaFingerprints.fingerprint("CRC-32", CURRENT));
    }
}
