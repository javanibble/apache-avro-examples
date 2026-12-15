package com.javanibble.module_03.section_02;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.EOFException;
import java.io.UncheckedIOException;

import com.javanibble.module_03.support.AvroBinary;

import org.apache.avro.AvroMissingFieldException;
import org.apache.avro.AvroTypeException;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.GenericRecordBuilder;
import org.junit.jupiter.api.Test;

/**
 * Module 3.2 – defaults do not apply when writing.
 */
class PaymentDefaultsTest {

    private final PaymentDefaults defaults = new PaymentDefaults();

    @Test
    void builderFillsInEveryDefault() {
        GenericRecord payment = defaults.build("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411);

        assertAll(
            () -> assertEquals("CHIP", payment.get("channel").toString()),
            () -> assertEquals(1, payment.get("installments")),
            () -> assertEquals(false, payment.get("threeDSecure")),
            () -> assertNull(payment.get("reference"))
        );
    }

    @Test
    void builderEnumDefaultIsAnEnumSymbol() {
        GenericRecord payment = defaults.build("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411);

        assertInstanceOf(GenericData.EnumSymbol.class, payment.get("channel"));
    }

    @Test
    void builderRefusesToBuildWithoutARequiredField() {
        GenericRecordBuilder incomplete = new GenericRecordBuilder(defaults.currentSchema()).set("paymentId", "P-1");

        AvroMissingFieldException e = assertThrows(AvroMissingFieldException.class, incomplete::build);

        assertEquals("Field cardToken type:STRING pos:1 not set and has no default value", e.getMessage());
    }

    @Test
    void plainRecordLeavesDefaultedFieldsNull() {
        GenericRecord payment = defaults.buildPlain("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411);

        assertNull(payment.get("channel"));
        assertNull(payment.get("installments"));
        assertNull(payment.get("threeDSecure"));
    }

    @Test
    void writerDoesNotUseDefaults() {
        GenericRecord payment = defaults.buildPlain("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411);

        // channel has a default of CHIP, but the writer only sees the null in the record.
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> defaults.encode(payment));

        assertEquals("value null is not a Channel at CardPayment.channel", e.getMessage());
    }

    @Test
    void readerFillsInFieldsTheWriterDidNotHave() {
        GenericRecord oldPayment = defaults.buildVersion1("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411);
        byte[] oldBytes = defaults.encode(oldPayment);

        GenericRecord current = defaults.readAsCurrent(oldBytes, defaults.version1Schema());

        assertEquals("P-1", current.get("paymentId").toString());
        assertEquals("CHIP", current.get("channel").toString());
        assertEquals(1, current.get("installments"));
        assertEquals(false, current.get("threeDSecure"));
        assertNull(current.get("reference"));
    }

    @Test
    void defaultsAreNotInTheBytes() {
        byte[] oldBytes = defaults.encode(defaults.buildVersion1("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411));
        byte[] newBytes = defaults.encode(defaults.build("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411));

        // The current payment writes its four defaulted fields: CHIP (1), 1 (1), false (1), null (1).
        assertEquals(oldBytes.length + 4, newBytes.length);
    }

    @Test
    void readingOldBytesWithOnlyTheNewSchemaFails() {
        byte[] oldBytes = defaults.encode(defaults.buildVersion1("P-1", "tok_4242", 2_500L, "EUR", "M-77", "Corner Shop", 5411));

        // Without the writer's schema there is no resolution, and the data runs out (Module 1.4).
        UncheckedIOException e = assertThrows(UncheckedIOException.class,
            () -> AvroBinary.decode(defaults.currentSchema(), oldBytes));

        assertInstanceOf(EOFException.class, e.getCause());
    }

    @Test
    void schemaStoresTheDefaultAsJsonButRecordsHoldAvroValues() {
        assertEquals("CHIP", defaults.currentSchema().getField("channel").defaultVal());
        assertInstanceOf(GenericData.EnumSymbol.class, defaults.defaultOf("channel"));
        assertNull(defaults.defaultOf("reference"));
    }
}
