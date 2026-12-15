package com.javanibble.module_01.section_05;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.javanibble.module_01.section_01.CustomerSchema;
import com.javanibble.module_01.section_02.CustomerRecordFactory;
import com.javanibble.module_01.section_03.CustomerBinaryCodec;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Module 1.5 – a container file carries its own schema.
 * <p>
 * Writes customers to a file in a temporary directory, then reads them back
 * without giving the reader a schema.
 */
class CustomerFileStoreTest {

    private final Schema schema = CustomerSchema.load();
    private final CustomerRecordFactory factory = new CustomerRecordFactory(schema);
    private final CustomerFileStore store = new CustomerFileStore(schema);

    private final List<GenericRecord> customers = List.of(
        factory.create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true),
        factory.create("C-1002", "Bob Jones", "bob@example.com", "Bobby", 1985, false),
        factory.create("C-1003", "Chloé Martin", "chloe@example.com", null, 2001, true));

    @TempDir
    Path dir;

    @Test
    void recordsComeBackInOrder() throws IOException {
        Path file = dir.resolve("customers.avro");
        store.write(file, customers);

        assertEquals(customers, CustomerFileStore.readAll(file));
    }

    @Test
    void readerNeedsNoSchemaBecauseTheFileHasOne() throws IOException {
        Path file = dir.resolve("customers.avro");
        store.write(file, customers);

        assertEquals(schema, CustomerFileStore.schemaOf(file));
    }

    @Test
    void fileStartsWithTheAvroMagicBytes() throws IOException {
        Path file = dir.resolve("customers.avro");
        store.write(file, customers);

        byte[] magic = Arrays.copyOf(Files.readAllBytes(file), 4);

        assertArrayEquals(new byte[] {'O', 'b', 'j', 1}, magic);
    }

    @Test
    void headerHoldsTheSchemaAsJson() throws IOException {
        Path file = dir.resolve("customers.avro");
        store.write(file, customers);

        String content = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);

        assertTrue(content.contains("avro.schema"));
        assertTrue(content.contains("\"name\":\"Customer\""));
        assertTrue(content.contains("\"namespace\":\"com.javanibble.customers\""));
    }

    @Test
    void headerCostsMoreThanASingleRecord() throws IOException {
        Path file = dir.resolve("one-customer.avro");
        GenericRecord ann = customers.getFirst();
        store.write(file, List.of(ann));

        long fileSize = Files.size(file);
        int recordSize = new CustomerBinaryCodec(schema).encode(ann).length;

        // 37 bytes of data in a file of several hundred bytes: container files suit many records.
        assertEquals(37, recordSize);
        assertTrue(fileSize > 10 * recordSize, "file size was " + fileSize);
    }

    @Test
    void emptyFileStillHoldsTheSchema() throws IOException {
        Path file = dir.resolve("no-customers.avro");
        store.write(file, List.of());

        assertEquals(List.of(), CustomerFileStore.readAll(file));
        assertEquals(schema, CustomerFileStore.schemaOf(file));
    }
}
