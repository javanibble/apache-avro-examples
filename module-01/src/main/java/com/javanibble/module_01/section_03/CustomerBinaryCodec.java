package com.javanibble.module_01.section_03;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DatumReader;
import org.apache.avro.io.DatumWriter;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Module 1.3 – a binary round trip.
 * <p>
 * Binary data holds values only. Field names and types stay in the schema, so
 * the bytes are small. Writing takes two collaborators:
 * <ul>
 *   <li>a {@link DatumWriter} walks the record, field by field, in schema order;</li>
 *   <li>an {@link org.apache.avro.io.Encoder} turns each value into bytes.</li>
 * </ul>
 * Reading mirrors this with a {@link DatumReader} and a {@link org.apache.avro.io.Decoder}.
 * <p>
 * The binary encoder buffers its output. Forgetting {@code flush()} leaves the
 * bytes in the buffer, and the output stream stays empty.
 */
public final class CustomerBinaryCodec {

    private final Schema schema;
    private final DatumWriter<GenericRecord> writer;
    private final DatumReader<GenericRecord> reader;

    public CustomerBinaryCodec(Schema schema) {
        this.schema = Objects.requireNonNull(schema, "schema");
        this.writer = new GenericDatumWriter<>(schema);
        this.reader = new GenericDatumReader<>(schema);
    }

    /**
     * Encodes one record as Avro binary.
     *
     * @throws NullPointerException if a field that does not allow {@code null} has no value
     * @throws ClassCastException if a field holds a value of the wrong Java type
     */
    public byte[] encode(GenericRecord customer) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            writer.write(customer, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Decodes bytes that were written with this codec's schema. */
    public GenericRecord decode(byte[] bytes) {
        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        try {
            return reader.read(null, decoder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Schema schema() {
        return schema;
    }
}
