package com.javanibble.module_02.section_06;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import com.javanibble.module_02.support.AvroBinary;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericFixed;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 2.6 – {@code fixed} is for bytes of known length.
 */
class StatementChecksumTest {

    private final StatementChecksum checksums = new StatementChecksum();

    private final byte[] content = "Opening balance 100.00".getBytes(StandardCharsets.UTF_8);
    private final GenericRecord statement = checksums.create("A", "2026-11", content);

    @Test
    void checksumIsAFixedOf32Bytes() {
        Schema checksum = checksums.checksumSchema();

        assertEquals(Schema.Type.FIXED, checksum.getType());
        assertEquals(32, checksum.getFixedSize());
        assertEquals("com.javanibble.accounts.Sha256", checksum.getFullName());
    }

    @Test
    void fixedIsWrittenWithoutALength() {
        byte[] digest = StatementChecksum.sha256(content);

        byte[] asFixed = AvroBinary.encode(checksums.checksumSchema(), new GenericData.Fixed(checksums.checksumSchema(), digest));
        byte[] asBytes = AvroBinary.encode(Schema.create(Schema.Type.BYTES), ByteBuffer.wrap(digest));

        assertArrayEquals(digest, asFixed);
        assertEquals(32, asFixed.length);
        assertEquals(33, asBytes.length, "bytes adds a length prefix");
    }

    @Test
    void statementSizeIsTheSumOfItsParts() {
        // "A" (2) + "2026-11" (8) + content: length + 22 bytes (23) + checksum (32).
        assertEquals(2 + 8 + 23 + 32, checksums.encode(statement).length);
    }

    @Test
    void decodedChecksumIsAGenericFixedAndStillVerifies() {
        GenericRecord decoded = checksums.decode(checksums.encode(statement));

        assertInstanceOf(GenericFixed.class, decoded.get("checksum"));
        assertInstanceOf(ByteBuffer.class, decoded.get("content"));
        assertTrue(StatementChecksum.verify(decoded));
    }

    @Test
    void changedContentNoLongerMatchesTheChecksum() {
        statement.put("content", ByteBuffer.wrap("Opening balance 900.00".getBytes(StandardCharsets.UTF_8)));

        assertFalse(StatementChecksum.verify(statement));
    }

    @Test
    void fixedValueThatIsTooShortFailsWhenWriting() {
        GenericData.Fixed tooShort = new GenericData.Fixed(checksums.checksumSchema(), new byte[16]);

        assertThrows(ArrayIndexOutOfBoundsException.class,
            () -> AvroBinary.encode(checksums.checksumSchema(), tooShort));
    }

    @Test
    void fixedValueThatIsTooLongIsSilentlyCut() {
        byte[] forty = new byte[40];
        Arrays.fill(forty, (byte) 7);

        byte[] written = AvroBinary.encode(checksums.checksumSchema(), new GenericData.Fixed(checksums.checksumSchema(), forty));

        // No error: the last 8 bytes are lost. Check the length yourself before writing.
        assertEquals(32, written.length);
    }

    @Test
    void fixedNeedsASize() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> SchemaParser.parseSingle("""
            {"type": "fixed", "name": "Sha256"}
            """));

        assertTrue(e.getMessage().startsWith("Invalid or no size"));
    }
}
