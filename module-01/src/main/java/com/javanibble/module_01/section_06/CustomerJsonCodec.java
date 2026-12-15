package com.javanibble.module_01.section_06;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.JsonDecoder;
import org.apache.avro.io.JsonEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Module 1.6 – JSON encoding.
 * <p>
 * Avro JSON is not ordinary JSON. It is a second encoding of the same data
 * model, and it still needs the schema to be read. The visible difference is
 * unions: a non-null union value is wrapped in an object named after its type,
 * as in {@code "preferredName": {"string": "Ann"}}. A {@code null} stays a plain
 * {@code null}.
 * <p>
 * Because of that wrapping, ordinary JSON from another system usually cannot be
 * read with this decoder. Avro JSON suits debugging and test fixtures, not
 * public APIs.
 */
public final class CustomerJsonCodec {

    private final Schema schema;
    private final GenericDatumWriter<GenericRecord> writer;
    private final GenericDatumReader<GenericRecord> reader;

    public CustomerJsonCodec(Schema schema) {
        this.schema = Objects.requireNonNull(schema, "schema");
        this.writer = new GenericDatumWriter<>(schema);
        this.reader = new GenericDatumReader<>(schema);
    }

    /** Encodes one record as compact Avro JSON. */
    public String toJson(GenericRecord customer) {
        return toJson(customer, false);
    }

    /** Encodes one record as Avro JSON, optionally indented for reading. */
    public String toJson(GenericRecord customer, boolean pretty) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            JsonEncoder encoder = EncoderFactory.get().jsonEncoder(schema, out, pretty);
            writer.write(customer, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    /**
     * Decodes one record from Avro JSON.
     *
     * @throws org.apache.avro.AvroTypeException if the JSON does not follow the schema,
     *         for example when a union value is not wrapped with its type
     */
    public GenericRecord fromJson(String json) {
        try {
            JsonDecoder decoder = DecoderFactory.get().jsonDecoder(schema, json);
            return reader.read(null, decoder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
