package com.javanibble.module_07.section_01;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;

import com.javanibble.module_07.support.AvroBinary;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.DecoderFactory;

/**
 * Module 7.1 – schema resolution.
 * <p>
 * Reading uses two schemas. Avro binary holds no field names, types or
 * markers, so only the <em>writer's</em> schema can say where each value
 * starts and ends. The <em>reader's</em> schema says what the application
 * wants back. {@link GenericDatumReader#GenericDatumReader(Schema, Schema)}
 * takes both and resolves one against the other:
 * <ul>
 *   <li>fields are matched by name, not by position;</li>
 *   <li>writer fields the reader doesn't have are read and skipped;</li>
 *   <li>reader fields the writer didn't have take their default (Section 7.2).</li>
 * </ul>
 * Here {@code consent-view.avsc} is a reader that wants only two of version 1's
 * six fields, in the opposite order.
 */
public final class ConsentReader {

    public static final Schema V1 = Schemas.load("/schemas/consent-v1.avsc");
    public static final Schema VIEW = Schemas.load("/schemas/consent-view.avsc");

    /** Creates a version 1 consent. */
    public GenericRecord consent(String consentId, String customerId, String scope, int maxPayments,
                                 Instant expiresAt, String note) {
        GenericRecord consent = new GenericData.Record(V1);
        consent.put("consentId", consentId);
        consent.put("customerId", customerId);
        consent.put("scope", scope);
        consent.put("maxPayments", maxPayments);
        consent.put("expiresAt", expiresAt.toEpochMilli());
        consent.put("note", note);
        return consent;
    }

    /** Writes a consent with its own schema. */
    public byte[] write(GenericRecord consent) {
        return AvroBinary.encode(consent);
    }

    /** Reads bytes with the schema that wrote them and the schema the caller wants. */
    public GenericRecord read(byte[] bytes, Schema writerSchema, Schema readerSchema) {
        return AvroBinary.decode(writerSchema, readerSchema, bytes);
    }

    /**
     * The mistake this section warns about: decoding with only the reader's schema,
     * as if it had written the bytes. The decoder then reads each value with the
     * wrong type, and fails or, worse, returns nonsense.
     */
    public GenericRecord readWithoutWriterSchema(byte[] bytes, Schema readerSchema) {
        try {
            return new GenericDatumReader<GenericRecord>(readerSchema)
                .read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
