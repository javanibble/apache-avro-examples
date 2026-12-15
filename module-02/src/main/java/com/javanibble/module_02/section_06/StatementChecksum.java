package com.javanibble.module_02.section_06;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericFixed;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.6 – fixed.
 * <p>
 * {@code fixed} is for byte values whose length never changes. The schema
 * declares the size, so the bytes are written without a length prefix. A
 * SHA-256 digest is always 32 bytes: as {@code fixed} it takes 32 bytes, as
 * {@code bytes} it would take 33.
 * <p>
 * {@code fixed} is a named type, like records and enums, so it can be reused by
 * name (Section 2.7). In the generic model its value is a
 * {@link GenericData.Fixed}; the statement content, declared as {@code bytes},
 * is a {@link ByteBuffer}.
 */
public final class StatementChecksum {

    public static final String RESOURCE = "/schemas/monthly-statement.avsc";

    private final Schema statementSchema = Schemas.load(RESOURCE);
    private final Schema checksumSchema = statementSchema.getField("checksum").schema();

    /** Creates a statement and stores the SHA-256 checksum of its content. */
    public GenericRecord create(String accountNumber, String period, byte[] content) {
        GenericRecord statement = new GenericData.Record(statementSchema);
        statement.put("accountNumber", accountNumber);
        statement.put("period", period);
        statement.put("content", ByteBuffer.wrap(content));
        statement.put("checksum", new GenericData.Fixed(checksumSchema, sha256(content)));
        return statement;
    }

    /** Recomputes the checksum of the content and compares it with the stored one. */
    public static boolean verify(GenericRecord statement) {
        ByteBuffer content = ((ByteBuffer) statement.get("content")).duplicate();
        byte[] bytes = new byte[content.remaining()];
        content.get(bytes);
        GenericFixed stored = (GenericFixed) statement.get("checksum");
        return MessageDigest.isEqual(sha256(bytes), stored.bytes());
    }

    public byte[] encode(GenericRecord statement) {
        return AvroBinary.encode(statementSchema, statement);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(statementSchema, bytes);
    }

    public Schema statementSchema() {
        return statementSchema;
    }

    public Schema checksumSchema() {
        return checksumSchema;
    }

    static byte[] sha256(byte[] content) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(content);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime must support SHA-256", e);
        }
    }
}
