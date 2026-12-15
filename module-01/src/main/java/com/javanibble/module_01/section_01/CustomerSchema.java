package com.javanibble.module_01.section_01;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;

/**
 * Module 1.1 – your first schema.
 * <p>
 * A schema describes the data. It is a JSON document, usually stored in an
 * {@code .avsc} file. {@link SchemaParser} turns that document into a
 * {@link Schema} object that you can inspect: its name, its fields and the
 * type of each field.
 * <p>
 * The customer schema lives at {@value #RESOURCE} on the classpath, under
 * {@code src/main/resources}. The other sections in this module load it
 * through this class.
 */
public final class CustomerSchema {

    /** Classpath location of the customer profile schema. */
    public static final String RESOURCE = "/schemas/customer.avsc";

    private CustomerSchema() {
    }

    /**
     * Loads and parses the customer schema from the classpath.
     *
     * @throws SchemaParseException if the file is not a valid Avro schema
     * @throws UncheckedIOException if the file cannot be read
     */
    public static Schema load() {
        try (InputStream in = CustomerSchema.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Schema not found on the classpath: " + RESOURCE);
            }
            return new SchemaParser().parse(in).mainSchema();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + RESOURCE, e);
        }
    }

    /**
     * Parses a schema from JSON text, such as the result of {@link Schema#toString()}.
     *
     * @throws SchemaParseException if the text is not a valid Avro schema
     */
    public static Schema parse(String json) {
        return SchemaParser.parseSingle(json);
    }
}
