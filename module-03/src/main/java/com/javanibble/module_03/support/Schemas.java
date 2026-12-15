package com.javanibble.module_03.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;

/**
 * Loads the schemas in {@code src/main/resources/schemas}. Module 1.1 explains how parsing works.
 */
public final class Schemas {

    private Schemas() {
    }

    /** Parses one self-contained schema file from the classpath, such as {@code /schemas/card-payment.avsc}. */
    public static Schema load(String resource) {
        return parse(new SchemaParser(), resource).mainSchema();
    }

    /** Parses a schema file from the classpath with the given parser, so that files can share types. */
    public static SchemaParser.ParseResult parse(SchemaParser parser, String resource) {
        try (InputStream in = Schemas.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Schema not found on the classpath: " + resource);
            }
            return parser.parse(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
    }
}
