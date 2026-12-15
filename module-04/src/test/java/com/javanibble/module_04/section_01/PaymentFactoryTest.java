package com.javanibble.module_04.section_01;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import com.javanibble.payments.initiation.Creditor;
import com.javanibble.payments.initiation.Currency;
import com.javanibble.payments.initiation.PaymentInitiation;
import com.javanibble.payments.initiation.Priority;

import org.apache.avro.AvroMissingFieldException;
import org.apache.avro.AvroRuntimeException;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.specific.SpecificRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 4.1 – the schema is the source of truth.
 * <p>
 * Every class used here, apart from the factory, was generated from
 * {@code payment-initiation.avsc} by the plugin during the build.
 */
class PaymentFactoryTest {

    private final PaymentInitiation payment = PaymentFactory.newPayment(
        "INS-1", "NL91ABNA0417164300", "Acme BV", "DE89370400440532013000",
        12_500L, Currency.EUR, LocalDate.of(2026, 12, 15));

    @Test
    void gettersAreTyped() {
        assertAll(
            () -> assertEquals("INS-1", payment.getInstructionId().toString()),
            () -> assertEquals(12_500L, payment.getAmountInCents()),
            () -> assertEquals(Currency.EUR, payment.getCurrency()),
            () -> assertEquals("Acme BV", payment.getCreditor().getName().toString()),
            () -> assertEquals("2026-12-15", payment.getRequestedExecutionDate().toString())
        );
    }

    @Test
    void avroEnumsBecomeJavaEnums() {
        assertEquals(Currency.class, payment.getCurrency().getClass());
        assertEquals(3, Currency.values().length);
    }

    @Test
    void builderFillsInSchemaDefaults() {
        assertEquals(Priority.NORMAL, payment.getPriority());
        assertNull(payment.getRemittanceInformation());
        assertNull(payment.getCreditor().getBic());
    }

    @Test
    void builderRefusesToBuildWithoutARequiredField() {
        PaymentInitiation.Builder incomplete = PaymentInitiation.newBuilder().setInstructionId("INS-2");

        AvroMissingFieldException e = assertThrows(AvroMissingFieldException.class, incomplete::build);

        assertEquals("Field debtorIban type:STRING pos:1 not set and has no default value", e.getMessage());
    }

    @Test
    void builderRejectsNullForARequiredFieldStraightAway() {
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> PaymentInitiation.newBuilder().setInstructionId(null));

        assertEquals("Field instructionId type:STRING pos:0 does not accept null values", e.getMessage());
    }

    @Test
    void builderCanStartFromACopy() {
        PaymentInitiation urgent = PaymentFactory.urgent(payment, "Invoice 2026-117");

        assertEquals(Priority.URGENT, urgent.getPriority());
        assertEquals("Invoice 2026-117", urgent.getRemittanceInformation().toString());
        assertEquals(Priority.NORMAL, payment.getPriority(), "the original is unchanged");
    }

    @Test
    void generatedClassesHaveValueEquality() {
        PaymentInitiation same = PaymentFactory.newPayment(
            "INS-1", "NL91ABNA0417164300", "Acme BV", "DE89370400440532013000",
            12_500L, Currency.EUR, LocalDate.of(2026, 12, 15));

        assertEquals(payment, same);
        assertEquals(payment.hashCode(), same.hashCode());
        assertNotEquals(payment, PaymentFactory.urgent(payment, "x"));
    }

    @Test
    void generatedClassIsAlsoAGenericRecord() {
        assertInstanceOf(SpecificRecord.class, payment);
        GenericRecord asGeneric = payment;

        assertEquals("INS-1", asGeneric.get("instructionId").toString());
    }

    @Test
    void generatedClassCarriesTheSchemaItCameFrom() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/avro/payment-initiation.avsc")) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            assertEquals(SchemaParser.parseSingle(json), PaymentInitiation.getClassSchema());
            assertEquals(PaymentInitiation.SCHEMA$, payment.getSchema());
        }
    }

    @Test
    void nestedRecordGetsItsOwnClass() {
        assertEquals("com.javanibble.payments.initiation.Creditor", Creditor.getClassSchema().getFullName());
        assertEquals(Creditor.class, payment.getCreditor().getClass());
    }
}
