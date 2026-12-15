package com.javanibble.module_01.section_04;

import java.io.IOException;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.DecoderFactory;

/**
 * Module 1.4 – the writer's schema.
 * <p>
 * Avro binary carries no field names, no types and no markers between values.
 * The bytes mean nothing without the schema that wrote them. This reader
 * decodes raw bytes with whatever schema it is given and trusts that it is the
 * writer's schema. It has no way to check.
 * <p>
 * When the schema is wrong, one of three things happens:
 * <ul>
 *   <li>the values come back <em>silently wrong</em>, for example swapped between two string fields;</li>
 *   <li>decoding <em>fails</em>, because a byte is read as the wrong type or the data runs out;</li>
 *   <li>decoding <em>stops early</em> and the remaining bytes are ignored.</li>
 * </ul>
 * Section 1.5 removes the problem by storing the schema with the data, and
 * Module 7 shows how a reader can safely use a different schema from the writer.
 */
public final class RawCustomerReader {

    private final GenericDatumReader<GenericRecord> reader;

    /**
     * @param assumedWriterSchema the schema the bytes are believed to have been written with
     */
    public RawCustomerReader(Schema assumedWriterSchema) {
        this.reader = new GenericDatumReader<>(Objects.requireNonNull(assumedWriterSchema, "assumedWriterSchema"));
    }

    /**
     * Decodes one record.
     *
     * @throws IOException if the data ends before the schema is satisfied
     * @throws org.apache.avro.AvroRuntimeException if a value cannot be decoded as the type the schema expects
     */
    public GenericRecord read(byte[] bytes) throws IOException {
        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        return reader.read(null, decoder);
    }

    /**
     * Decodes one record and reports whether every byte was used.
     * A {@code false} result means the schema did not describe all of the data.
     */
    public boolean consumesAllBytes(byte[] bytes) throws IOException {
        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        reader.read(null, decoder);
        return decoder.isEnd();
    }
}
