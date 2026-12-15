package com.javanibble.module_02.support;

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

    /** Parses a schema file from the classpath, such as {@code /schemas/bank-account.avsc}. */
    public static Schema load(String resource) {
        return loadAll(resource).mainSchema();
    }

    /** Parses a schema file and also returns every named type it defines. */
    public static SchemaParser.ParseResult loadAll(String resource) {
        try (InputStream in = Schemas.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Schema not found on the classpath: " + resource);
            }
            return new SchemaParser().parse(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
    }
}
