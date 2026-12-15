package com.javanibble.module_03.section_05;

import static com.javanibble.module_03.section_05.PaymentSchemaLoader.MONEY;
import static com.javanibble.module_03.section_05.PaymentSchemaLoader.PAYMENT;
import static com.javanibble.module_03.section_05.PaymentSchemaLoader.REFUND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 3.5 – one parser shares types between files.
 */
class PaymentSchemaLoaderTest {

    @Test
    void sharedTypeFirstLoadsEveryFile() {
        Map<String, Schema> schemas = PaymentSchemaLoader.load(MONEY, PAYMENT, REFUND);

        assertEquals(List.of(
            "com.javanibble.common.Money",
            "com.javanibble.payments.Payment",
            "com.javanibble.payments.Refund"), List.copyOf(schemas.keySet()));
    }

    @Test
    void sharedTypeLastAlsoWorks() {
        Map<String, Schema> schemas = PaymentSchemaLoader.load(PAYMENT, REFUND, MONEY);

        Schema amount = schemas.get("com.javanibble.payments.Payment").getField("amount").schema();
        assertEquals("com.javanibble.common.Money", amount.getFullName());
    }

    @Test
    void orderDoesNotChangeTheResult() {
        assertEquals(
            PaymentSchemaLoader.load(MONEY, PAYMENT, REFUND).get("com.javanibble.payments.Payment"),
            PaymentSchemaLoader.load(PAYMENT, REFUND, MONEY).get("com.javanibble.payments.Payment"));
    }

    @Test
    void filesShareOneDefinitionOfTheType() {
        Map<String, Schema> schemas = PaymentSchemaLoader.load(MONEY, PAYMENT, REFUND);

        Schema money = schemas.get("com.javanibble.common.Money");
        Schema payment = schemas.get("com.javanibble.payments.Payment");
        Schema refund = schemas.get("com.javanibble.payments.Refund");

        assertSame(money, payment.getField("amount").schema());
        assertSame(money, refund.getField("amount").schema());
        assertSame(money, payment.getField("fee").schema().getTypes().get(1));
    }

    @Test
    void fileThatUsesASharedTypeCannotBeParsedAlone() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> PaymentSchemaLoader.loadAlone(PAYMENT));

        assertEquals("Undefined schema: com.javanibble.common.Money", e.getMessage());
    }

    @Test
    void sharedTypeOnItsOwnIsSelfContained() {
        assertEquals("com.javanibble.common.Money", PaymentSchemaLoader.loadAlone(MONEY).getFullName());
    }

    @Test
    void resolvedSchemaPrintsAsOneSelfContainedSchema() {
        Schema payment = PaymentSchemaLoader.load(MONEY, PAYMENT).get("com.javanibble.payments.Payment");

        // Money is printed in full where it is first used, so the text parses on its own.
        Schema reparsed = SchemaParser.parseSingle(payment.toString());

        assertEquals(payment, reparsed);
    }

    @Test
    void sameFileTwiceIsHarmless() {
        Map<String, Schema> schemas = PaymentSchemaLoader.load(MONEY, MONEY, PAYMENT);

        assertEquals(2, schemas.size());
    }
}
