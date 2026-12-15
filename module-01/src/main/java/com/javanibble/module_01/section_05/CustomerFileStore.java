package com.javanibble.module_01.section_05;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 1.5 – your first data file.
 * <p>
 * An Avro object container file carries its own schema. {@link DataFileWriter}
 * stores the writer's schema as JSON in the file header, followed by the
 * records in binary. A reader needs nothing else: {@link #readAll(Path)} creates
 * its {@link GenericDatumReader} without a schema and takes it from the file.
 * <p>
 * The header costs a few hundred bytes once per file, so container files suit
 * many records, not single messages. Module 8 looks inside the file format,
 * and Module 9 covers single messages.
 */
public final class CustomerFileStore {

    private final Schema schema;

    public CustomerFileStore(Schema schema) {
        this.schema = Objects.requireNonNull(schema, "schema");
    }

    /** Writes the customers to a new container file, replacing any existing file. */
    public void write(Path file, List<GenericRecord> customers) throws IOException {
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>(schema))) {
            writer.create(schema, file.toFile());
            for (GenericRecord customer : customers) {
                writer.append(customer);
            }
        }
    }

    /** Reads every record in the file, using only the schema stored in the file. */
    public static List<GenericRecord> readAll(Path file) throws IOException {
        List<GenericRecord> customers = new ArrayList<>();
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file.toFile(), new GenericDatumReader<>())) {
            for (GenericRecord customer : reader) {
                customers.add(customer);
            }
        }
        return customers;
    }

    /** Returns the writer's schema stored in the file header. */
    public static Schema schemaOf(Path file) throws IOException {
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file.toFile(), new GenericDatumReader<>())) {
            return reader.getSchema();
        }
    }
}
