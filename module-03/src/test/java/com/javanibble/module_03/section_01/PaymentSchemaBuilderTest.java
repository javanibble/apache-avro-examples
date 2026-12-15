package com.javanibble.module_03.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import com.javanibble.module_03.support.Schemas;

import org.apache.avro.JsonProperties;
import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.SchemaFormatter;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 3.1 – schemas can be built in code.
 */
class PaymentSchemaBuilderTest {

    private final Schema fromFile = Schemas.load("/schemas/card-payment.avsc");

    @Test
    void builtSchemaEqualsTheParsedFile() {
        assertEquals(fromFile, PaymentSchemaBuilder.cardPayment());
    }

    @Test
    void builtSchemaPrintsAsTheSameJson() {
        assertEquals(fromFile.toString(), PaymentSchemaBuilder.cardPayment().toString());
    }

    @Test
    void equalityIgnoresDocumentation() {
        Schema withoutDocs = SchemaParser.parseSingle(fromFile.toString()
            .replace("\"doc\":\"A card payment authorised at a merchant.\",", ""));

        assertEquals(fromFile, withoutDocs);
        assertNotEquals(fromFile.toString(), withoutDocs.toString());
    }

    @Test
    void currenciesCanBeSuppliedAtRuntime() {
        Schema schema = PaymentSchemaBuilder.cardPayment(List.of("EUR", "CHF"));

        assertEquals(List.of("EUR", "CHF"), schema.getField("currency").schema().getEnumSymbols());
        assertNotEquals(fromFile, schema);
    }

    @Test
    void shortcutsProduceTheUsualShapes() {
        Schema schema = PaymentSchemaBuilder.cardPayment();

        // requiredString: a plain string with no default.
        assertEquals(Schema.Type.STRING, schema.getField("paymentId").schema().getType());
        assertEquals(false, schema.getField("paymentId").hasDefaultValue());

        // optionalString: ["null", "string"] with a null default.
        Schema.Field reference = schema.getField("reference");
        assertEquals(List.of(Schema.Type.NULL, Schema.Type.STRING),
            reference.schema().getTypes().stream().map(Schema::getType).toList());
        assertEquals(JsonProperties.NULL_VALUE, reference.defaultVal());
    }

    @Test
    void typedDefaultsAreStoredWithTheirType() {
        Schema schema = PaymentSchemaBuilder.cardPayment();

        assertEquals(1, schema.getField("installments").defaultVal());
        assertEquals(false, schema.getField("threeDSecure").defaultVal());
        assertEquals("CHIP", schema.getField("channel").defaultVal());
    }

    @Test
    void builtSchemaPrintsAsJsonThatAnyParserReads() {
        String json = SchemaFormatter.format("json/pretty", PaymentSchemaBuilder.cardPayment());

        assertEquals(fromFile, SchemaParser.parseSingle(json));
    }

    @Test
    void builderValidatesNamesLikeTheParser() {
        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> SchemaBuilder.record("Card Payment").fields().endRecord());

        assertEquals("Illegal character in: Card Payment", e.getMessage());
    }

    @Test
    void runtimeCurrencyMustBeAValidSymbol() {
        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> PaymentSchemaBuilder.cardPayment(List.of("EUR", "EU R")));

        assertEquals("Illegal character in: EU R", e.getMessage());
    }

    @Test
    void runtimeCurrenciesMustBeUnique() {
        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> PaymentSchemaBuilder.cardPayment(List.of("EUR", "EUR")));

        assertEquals("Duplicate enum symbol: EUR", e.getMessage());
    }

    @Test
    void emptyCurrencyListIsRejectedBeforeTheBuilderSeesIt() {
        assertThrows(IllegalArgumentException.class, () -> PaymentSchemaBuilder.cardPayment(List.of()));
    }

    @Test
    void builderItselfAcceptsAnEnumWithNoSymbols() {
        Schema empty = SchemaBuilder.enumeration("Currency").symbols();

        // Valid to Avro, useless in practice: no value can ever be written.
        assertEquals(List.of(), empty.getEnumSymbols());
    }
}
