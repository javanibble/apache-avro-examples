package com.javanibble.module_06.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Encodes and decodes any value in Avro binary with a given generic data model.
 * <p>
 * The data model decides which logical types are converted. {@code GenericData.get()}
 * has no conversions, so it reads a {@code date} as an {@code Integer}. A model
 * with {@code DateConversion} added reads it as a {@code LocalDate}.
 */
public final class AvroBinary {

    private AvroBinary() {
    }

    public static byte[] encode(Schema schema, GenericData model, Object datum) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new GenericDatumWriter<>(schema, model).write(datum, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    @SuppressWarnings("unchecked")
    public static <T> T decode(Schema schema, GenericData model, byte[] bytes) {
        try {
            return (T) new GenericDatumReader<>(schema, schema, model).read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
