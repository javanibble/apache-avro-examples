package com.javanibble.module_03.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Encodes and decodes any value in Avro binary, using the generic data model.
 * Module 1.3 explains the writer, the encoder and why {@code flush()} matters.
 */
public final class AvroBinary {

    private AvroBinary() {
    }

    public static byte[] encode(Schema schema, Object datum) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new GenericDatumWriter<>(schema).write(datum, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Decodes bytes with the schema that wrote them. */
    public static <T> T decode(Schema writerSchema, byte[] bytes) {
        return decode(writerSchema, writerSchema, bytes);
    }

    /**
     * Decodes bytes written with one schema into the shape of another. Fields the
     * writer did not have are filled from the reader's defaults. Module 7 covers
     * the rules in full.
     */
    @SuppressWarnings("unchecked")
    public static <T> T decode(Schema writerSchema, Schema readerSchema, byte[] bytes) {
        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        try {
            return (T) new GenericDatumReader<>(writerSchema, readerSchema).read(null, decoder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
