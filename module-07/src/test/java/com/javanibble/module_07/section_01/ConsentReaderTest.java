package com.javanibble.module_07.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 7.1 – reading uses two schemas.
 */
class ConsentReaderTest {

    private final ConsentReader reader = new ConsentReader();
    private final Instant expiresAt = Instant.parse("2026-12-15T08:10:00Z");
    private final byte[] bytes = reader.write(
        reader.consent("C-1", "CUST-7", "accounts", 4, expiresAt, "Budgeting app"));

    @Test
    void sameSchemaOnBothSidesGivesBackEveryField() {
        GenericRecord consent = reader.read(bytes, ConsentReader.V1, ConsentReader.V1);

        assertEquals(new Utf8("CUST-7"), consent.get("customerId"));
        assertEquals(new Utf8("Budgeting app"), consent.get("note"));
    }

    @Test
    void readerSchemaShapesTheResult() {
        GenericRecord view = reader.read(bytes, ConsentReader.V1, ConsentReader.VIEW);

        assertEquals(ConsentReader.VIEW, view.getSchema());
        assertEquals(List.of("expiresAt", "consentId"),
            view.getSchema().getFields().stream().map(Schema.Field::name).toList());
    }

    @Test
    void fieldsMatchByNameNotPosition() {
        GenericRecord view = reader.read(bytes, ConsentReader.V1, ConsentReader.VIEW);

        // consentId is the first field written but the second field read.
        assertEquals(0, ConsentReader.V1.getField("consentId").pos());
        assertEquals(1, ConsentReader.VIEW.getField("consentId").pos());
        assertEquals(new Utf8("C-1"), view.get("consentId"));
        assertEquals(expiresAt.toEpochMilli(), view.get("expiresAt"));
    }

    @Test
    void writerFieldsTheReaderDoesNotWantAreSkipped() {
        GenericRecord view = reader.read(bytes, ConsentReader.V1, ConsentReader.VIEW);

        assertNull(view.getSchema().getField("customerId"));
        assertThrows(AvroRuntimeException.class, () -> view.get("customerId"));
    }

    @Test
    void readingWithoutTheWriterSchemaMisreadsTheBytes() {
        // The view expects a long first, but the bytes start with the string "C-1".
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> reader.readWithoutWriterSchema(bytes, ConsentReader.VIEW));

        assertEquals("Malformed data. Length is negative: -34", e.getMessage());
    }

    @Test
    void bytesHoldValuesOnly() {
        // Six values and no field names: "customerId" alone would take 10 bytes.
        assertEquals(42, bytes.length);
    }

    @Test
    void javaDecoderDoesNotCompareRecordNames() {
        // The specification says record names must match, but Avro 1.12.2's Java
        // decoder doesn't check them. Section 7.6's checker does, so don't rely on this.
        Schema otherName = SchemaParser.parseSingle("""
            {"type": "record", "name": "Other", "namespace": "com.javanibble.consent",
             "fields": [{"name": "consentId", "type": "string"}]}
            """);

        assertEquals(new Utf8("C-1"), reader.read(bytes, ConsentReader.V1, otherName).get("consentId"));
    }
}
