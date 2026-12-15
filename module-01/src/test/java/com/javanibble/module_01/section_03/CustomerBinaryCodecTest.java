package com.javanibble.module_01.section_03;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import com.javanibble.module_01.section_01.CustomerSchema;
import com.javanibble.module_01.section_02.CustomerRecordFactory;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 1.3 – binary data holds values only.
 * <p>
 * Encodes a customer, decodes it again, and looks at the bytes in between.
 */
class CustomerBinaryCodecTest {

    private final Schema schema = CustomerSchema.load();
    private final CustomerRecordFactory factory = new CustomerRecordFactory(schema);
    private final CustomerBinaryCodec codec = new CustomerBinaryCodec(schema);

    private final GenericRecord ann =
        factory.create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true);

    @Test
    void roundTripGivesAnEqualRecord() {
        GenericRecord decoded = codec.decode(codec.encode(ann));

        assertEquals(ann, decoded);
    }

    @Test
    void bytesHoldOnlyTheValues() {
        byte[] bytes = codec.encode(ann);

        // length 6 + "C-1001" | length 9 + "Ann Smith" | length 15 + "ann@example.com"
        // | union branch 0 (null) | 1990 as a zig-zag varint | true
        assertEquals(
            "0c432d31303031" + "12416e6e20536d697468" + "1e616e6e406578616d706c652e636f6d"
                + "00" + "8c1f" + "01",
            HexFormat.of().formatHex(bytes));
        assertEquals(37, bytes.length);
    }

    @Test
    void fieldNamesAreNotInTheBytes() {
        String bytesAsText = new String(codec.encode(ann), StandardCharsets.ISO_8859_1);

        assertTrue(bytesAsText.contains("Ann Smith"));
        assertFalse(bytesAsText.contains("fullName"));
        assertFalse(bytesAsText.contains("customerId"));
    }

    @Test
    void anOptionalValueCostsItsBranchIndexPlusTheValue() {
        GenericRecord annie = factory.create("C-1001", "Ann Smith", "ann@example.com", "Annie", 1990, true);

        // null costs 1 byte; "Annie" costs 1 (branch) + 1 (length) + 5 (characters).
        assertEquals(37 + 6, codec.encode(annie).length);
    }

    @Test
    void stringsAreDecodedAsUtf8() {
        GenericRecord decoded = codec.decode(codec.encode(ann));

        Object fullName = decoded.get("fullName");
        assertInstanceOf(Utf8.class, fullName);
        assertEquals("Ann Smith", fullName.toString());
        // A Utf8 is never equal to a String. Module 2.1 comes back to this trap.
        assertFalse(fullName.equals("Ann Smith"));
    }

    @Test
    void forgettingFlushLosesTheData() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new GenericDatumWriter<GenericRecord>(schema).write(ann, encoder);

        assertEquals(0, out.size(), "nothing reaches the stream before flush()");

        encoder.flush();
        assertArrayEquals(codec.encode(ann), out.toByteArray());
    }

    @Test
    void missingRequiredValueFailsWhenWriting() {
        GenericRecord noEmail = new GenericData.Record(schema);
        noEmail.put("customerId", "C-1002");
        noEmail.put("fullName", "Bob Jones");
        noEmail.put("yearOfBirth", 1985);
        noEmail.put("marketingConsent", false);

        NullPointerException e = assertThrows(NullPointerException.class, () -> codec.encode(noEmail));

        assertEquals("null value for (non-nullable) string at Customer.email", e.getMessage());
    }

    @Test
    void wrongValueTypeFailsWhenWriting() {
        ann.put("yearOfBirth", "1990");

        ClassCastException e = assertThrows(ClassCastException.class, () -> codec.encode(ann));

        assertTrue(e.getMessage().endsWith("cannot be cast to expected type int at Customer.yearOfBirth"));
    }
}
