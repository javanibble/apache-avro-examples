package com.javanibble.module_01.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.EOFException;
import java.io.IOException;

import com.javanibble.module_01.section_01.CustomerSchema;
import com.javanibble.module_01.section_02.CustomerRecordFactory;
import com.javanibble.module_01.section_03.CustomerBinaryCodec;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 1.4 – bytes mean nothing without the schema that wrote them.
 * <p>
 * Every test decodes the same 37 bytes, written with the customer schema.
 * Only the first test reads them with that schema.
 */
class RawCustomerReaderTest {

    private final Schema writerSchema = CustomerSchema.load();

    private final byte[] bytes = new CustomerBinaryCodec(writerSchema).encode(
        new CustomerRecordFactory(writerSchema)
            .create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true));

    @Test
    void writersSchemaReadsTheDataCorrectly() throws IOException {
        RawCustomerReader reader = new RawCustomerReader(writerSchema);

        GenericRecord customer = reader.read(bytes);

        assertEquals("Ann Smith", customer.get("fullName").toString());
        assertEquals("ann@example.com", customer.get("email").toString());
        assertTrue(reader.consumesAllBytes(bytes));
    }

    @Test
    void swappedFieldsGiveSilentlyWrongValues() throws IOException {
        Schema swapped = CustomerSchema.parse("""
            {"type": "record", "name": "Customer", "namespace": "com.javanibble.customers",
             "fields": [
               {"name": "customerId", "type": "string"},
               {"name": "email", "type": "string"},
               {"name": "fullName", "type": "string"},
               {"name": "preferredName", "type": ["null", "string"], "default": null},
               {"name": "yearOfBirth", "type": "int"},
               {"name": "marketingConsent", "type": "boolean"}
             ]}
            """);

        GenericRecord customer = new RawCustomerReader(swapped).read(bytes);

        // No error: both fields are strings, so the bytes decode, just into the wrong fields.
        assertEquals("ann@example.com", customer.get("fullName").toString());
        assertEquals("Ann Smith", customer.get("email").toString());
    }

    @Test
    void wrongTypeMisreadsTheBytes() {
        Schema intFirst = CustomerSchema.parse("""
            {"type": "record", "name": "Customer", "namespace": "com.javanibble.customers",
             "fields": [
               {"name": "customerId", "type": "int"},
               {"name": "fullName", "type": "string"}
             ]}
            """);

        // The length byte of "C-1001" is read as the int 6, then the letter 'C' is read as a string length.
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> new RawCustomerReader(intFirst).read(bytes));

        assertEquals("Malformed data. Length is negative: -34", e.getMessage());
    }

    @Test
    void schemaWithAnExtraFieldRunsOutOfData() {
        Schema withSegment = CustomerSchema.parse(writerSchema.toString()
            .replace("]}", ",{\"name\":\"segment\",\"type\":\"string\"}]}"));

        assertThrows(EOFException.class, () -> new RawCustomerReader(withSegment).read(bytes));
    }

    @Test
    void schemaWithFewerFieldsStopsEarlyAndIgnoresTheRest() throws IOException {
        Schema idAndNameOnly = CustomerSchema.parse("""
            {"type": "record", "name": "Customer", "namespace": "com.javanibble.customers",
             "fields": [
               {"name": "customerId", "type": "string"},
               {"name": "fullName", "type": "string"}
             ]}
            """);
        RawCustomerReader reader = new RawCustomerReader(idAndNameOnly);

        GenericRecord customer = reader.read(bytes);

        assertEquals("Ann Smith", customer.get("fullName").toString());
        assertFalse(reader.consumesAllBytes(bytes), "the email, year of birth and consent are left unread");
    }
}
