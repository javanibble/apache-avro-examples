package com.javanibble.module_01.section_01;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.avro.AvroTypeException;
import org.apache.avro.JsonProperties;
import org.apache.avro.Schema;
import org.apache.avro.Schema.Field;
import org.apache.avro.SchemaFormatter;
import org.apache.avro.SchemaParseException;
import org.junit.jupiter.api.Test;

/**
 * Module 1.1 – a schema describes the data.
 * <p>
 * Parses {@code customer.avsc} and inspects the resulting {@link Schema}:
 * its name, its fields in declaration order, and the type of each field.
 */
class CustomerSchemaTest {

    private final Schema schema = CustomerSchema.load();

    @Test
    void customerIsANamedRecord() {
        assertAll(
            () -> assertEquals(Schema.Type.RECORD, schema.getType()),
            () -> assertEquals("Customer", schema.getName()),
            () -> assertEquals("com.javanibble.customers", schema.getNamespace()),
            () -> assertEquals("com.javanibble.customers.Customer", schema.getFullName()),
            () -> assertEquals("A customer profile held by the bank.", schema.getDoc())
        );
    }

    @Test
    void fieldsKeepTheirDeclaredOrder() {
        List<String> names = schema.getFields().stream().map(Field::name).toList();

        assertEquals(
            List.of("customerId", "fullName", "email", "preferredName", "yearOfBirth", "marketingConsent"),
            names);
        assertEquals(3, schema.getField("preferredName").pos());
    }

    @Test
    void eachFieldHasAType() {
        assertAll(
            () -> assertEquals(Schema.Type.STRING, schema.getField("customerId").schema().getType()),
            () -> assertEquals(Schema.Type.INT, schema.getField("yearOfBirth").schema().getType()),
            () -> assertEquals(Schema.Type.BOOLEAN, schema.getField("marketingConsent").schema().getType())
        );
    }

    @Test
    void optionalFieldIsAUnionWithNullAndANullDefault() {
        Field preferredName = schema.getField("preferredName");

        assertEquals(Schema.Type.UNION, preferredName.schema().getType());
        assertEquals(
            List.of(Schema.Type.NULL, Schema.Type.STRING),
            preferredName.schema().getTypes().stream().map(Schema::getType).toList());
        assertTrue(preferredName.hasDefaultValue());
        assertEquals(JsonProperties.NULL_VALUE, preferredName.defaultVal());
    }

    @Test
    void unknownFieldNameReturnsNull() {
        assertEquals(null, schema.getField("nickname"));
    }

    @Test
    void schemaPrintsBackAsJsonThatParsesToAnEqualSchema() {
        String json = SchemaFormatter.format("json/pretty", schema);

        Schema reparsed = CustomerSchema.parse(json);

        assertNotSame(schema, reparsed);
        assertEquals(schema, reparsed);
    }

    @Test
    void recordWithoutFieldsIsRejected() {
        SchemaParseException e = assertThrows(SchemaParseException.class,
            () -> CustomerSchema.parse("""
                {"type": "record", "name": "Customer"}
                """));

        assertTrue(e.getMessage().startsWith("Record has no fields"));
    }

    @Test
    void unknownTypeNameIsRejected() {
        AvroTypeException e = assertThrows(AvroTypeException.class,
            () -> CustomerSchema.parse("""
                {"type": "record", "name": "Customer",
                 "fields": [{"name": "nickname", "type": "text"}]}
                """));

        assertEquals("Undefined schema: text", e.getMessage());
    }
}
