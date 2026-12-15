package com.javanibble.module_03.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 3.4 – bad schemas fail at parse time.
 * <p>
 * Each schema here is a small variation on a card payment, broken in one way.
 */
class PaymentSchemaRulesTest {

    @Test
    void cardPaymentSchemaHasNoProblems() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/schemas/card-payment.avsc")) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            assertEquals(Optional.empty(), PaymentSchemaRules.problemWith(json));
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        space in a record name     | {"type": "record", "name": "Card Payment", "fields": []}                                    | Illegal character in: Card Payment
        dash in a field name       | {"type": "record", "name": "CardPayment", "fields": [{"name": "amount-in-cents", "type": "long"}]} | Illegal character in: amount-in-cents
        digit first in a name      | {"type": "record", "name": "3DSecureCheck", "fields": []}                                   | Illegal initial character: 3DSecureCheck
        record without a name      | {"type": "record", "fields": []}                                                            | No name in schema: {"type":"record","fields":[]}
        field without a type       | {"type": "record", "name": "CardPayment", "fields": [{"name": "amountInCents"}]}             | No field type: {"name":"amountInCents"}
        enum default not a symbol  | {"type": "enum", "name": "Channel", "symbols": ["CHIP", "ONLINE"], "default": "SWIPE"}      | The Enum Default: SWIPE is not in the enum symbol set: [CHIP, ONLINE]
        """)
    void structuralMistakesThrowSchemaParseException(String mistake, String schemaJson, String message) {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> PaymentSchemaRules.parse(schemaJson));

        assertEquals(message, e.getMessage());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        string default for a long  | {"type": "record", "name": "CardPayment", "fields": [{"name": "amountInCents", "type": "long", "default": "100"}]} | Invalid default for field amountInCents: "100" not a "long"
        int default out of range   | {"type": "record", "name": "CardPayment", "fields": [{"name": "installments", "type": "int", "default": 3000000000}]} | Invalid default for field installments: 3000000000 not a "int"
        decimal default for an int | {"type": "record", "name": "CardPayment", "fields": [{"name": "installments", "type": "int", "default": 1.5}]} | Invalid default for field installments: 1.5 not a "int"
        named after a primitive    | {"type": "record", "name": "string", "fields": []}                                           | Schemas may not be named after primitives: string
        unknown type               | {"type": "record", "name": "CardPayment", "fields": [{"name": "amount", "type": "money"}]}   | Undefined schema: money
        """)
    void typeMistakesThrowAvroTypeException(String mistake, String schemaJson, String message) {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> PaymentSchemaRules.parse(schemaJson));

        assertEquals(message, e.getMessage());
    }

    @Test
    void duplicateFieldNameIsRejected() {
        Optional<String> problem = PaymentSchemaRules.problemWith("""
            {"type": "record", "name": "CardPayment", "fields": [
              {"name": "amountInCents", "type": "long"},
              {"name": "amountInCents", "type": "int"}
            ]}
            """);

        assertTrue(problem.orElseThrow().startsWith("Duplicate field amountInCents in record CardPayment"));
    }

    @Test
    void textThatIsNotJsonIsRejected() {
        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> PaymentSchemaRules.parse("{\"type\": \"record\", "));

        assertTrue(e.getMessage().contains("JsonParseException"));
    }

    @Test
    void bothExceptionsAreAvroRuntimeExceptions() {
        assertTrue(AvroRuntimeException.class.isAssignableFrom(SchemaParseException.class));
        assertTrue(AvroRuntimeException.class.isAssignableFrom(AvroTypeException.class));
    }

    @Test
    void parserMissesAnEnumFieldDefaultThatIsNotASymbol() {
        String schemaJson = """
            {"type": "record", "name": "CardPayment", "fields": [
              {"name": "channel", "type": {"type": "enum", "name": "Channel", "symbols": ["CHIP", "ONLINE"]},
               "default": "SWIPE"}
            ]}
            """;

        // The plain parser accepts it...
        Schema schema = SchemaParser.parseSingle(schemaJson);
        assertEquals("SWIPE", schema.getField("channel").defaultVal());

        // ...so checkDefaults forces the conversion that would otherwise fail much later.
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> PaymentSchemaRules.checkDefaults(schema));
        assertEquals("enum value 'SWIPE' is not in the enum symbol set: [CHIP, ONLINE]", e.getMessage());
    }

    @Test
    void checkDefaultsLooksInsideNestedRecords() {
        Optional<String> problem = PaymentSchemaRules.problemWith("""
            {"type": "record", "name": "CardPayment", "fields": [
              {"name": "merchant", "type": {"type": "record", "name": "Merchant", "fields": [
                {"name": "tier", "type": {"type": "enum", "name": "Tier", "symbols": ["SMALL", "LARGE"]}, "default": "MEDIUM"}
              ]}}
            ]}
            """);

        assertEquals(Optional.of("enum value 'MEDIUM' is not in the enum symbol set: [SMALL, LARGE]"), problem);
    }

    @Test
    void nonAsciiNamesAreAcceptedByDefaultButNotPortable() {
        String schemaJson = """
            {"type": "record", "name": "Zahlungsempfänger", "fields": []}
            """;

        assertEquals("Zahlungsempfänger", PaymentSchemaRules.parse(schemaJson).getName());

        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> PaymentSchemaRules.parsePortable(schemaJson));
        assertEquals("Illegal character in: Zahlungsempfänger", e.getMessage());
    }
}
