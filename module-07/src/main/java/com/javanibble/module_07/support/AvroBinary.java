package com.javanibble.module_07.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Encodes and decodes records in Avro binary, using the generic data model.
 * Module 1.3 explains the writer, the encoder and why {@code flush()} matters.
 */
public final class AvroBinary {

    private AvroBinary() {
    }

    /** Writes a record with its own schema, which becomes the writer's schema. */
    public static byte[] encode(GenericRecord record) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new GenericDatumWriter<GenericRecord>(record.getSchema()).write(record, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Reads bytes written with {@code writerSchema} into the shape of {@code readerSchema}. */
    public static GenericRecord decode(Schema writerSchema, Schema readerSchema, byte[] bytes) {
        try {
            return new GenericDatumReader<GenericRecord>(writerSchema, readerSchema)
                .read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Writes a record with its own schema, then reads it back with another: what happens when versions meet. */
    public static GenericRecord readAs(GenericRecord written, Schema readerSchema) {
        return decode(written.getSchema(), readerSchema, encode(written));
    }
}
