package com.javanibble.module_02.section_01;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.ByteBuffer;
import java.util.HexFormat;
import java.util.List;

import com.javanibble.module_02.support.AvroBinary;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 2.1 – there are eight primitive types.
 * <p>
 * Shows the Java type each primitive becomes when decoded, how many bytes it
 * takes, and the {@code Utf8} trap.
 */
class AccountPrimitivesTest {

    private static final HexFormat HEX = HexFormat.of();

    private final AccountPrimitives primitives = new AccountPrimitives();

    private final GenericRecord account = primitives.create(
        "NL91ABNA0417164300", true, 1234, 1_767_225_600_000L, 0.025f, 1520.75, new byte[] {1, 2, 3});

    @Test
    void schemaUsesAllEightPrimitives() {
        List<Schema.Type> types = primitives.schema().getFields().stream()
            .map(field -> field.schema().getType())
            .toList();

        assertEquals(List.of(
            Schema.Type.STRING, Schema.Type.BOOLEAN, Schema.Type.INT, Schema.Type.LONG,
            Schema.Type.FLOAT, Schema.Type.DOUBLE, Schema.Type.BYTES, Schema.Type.NULL), types);
    }

    @Test
    void eachPrimitiveDecodesToItsGenericJavaType() {
        GenericRecord decoded = primitives.decode(primitives.encode(account));

        assertAll(
            () -> assertInstanceOf(Utf8.class, decoded.get("accountNumber")),
            () -> assertInstanceOf(Boolean.class, decoded.get("overdraftAllowed")),
            () -> assertInstanceOf(Integer.class, decoded.get("branchCode")),
            () -> assertInstanceOf(Long.class, decoded.get("openedAtEpochMillis")),
            () -> assertInstanceOf(Float.class, decoded.get("interestRate")),
            () -> assertInstanceOf(Double.class, decoded.get("balance")),
            () -> assertInstanceOf(ByteBuffer.class, decoded.get("signatureImage")),
            () -> assertNull(decoded.get("legacyReference"))
        );
    }

    @Test
    void decodedStringIsNotEqualToAJavaString() {
        GenericRecord decoded = primitives.decode(primitives.encode(account));
        Object accountNumber = decoded.get("accountNumber");

        // The trap: a Utf8 and a String with the same text are not equal, in either direction.
        assertNotEquals("NL91ABNA0417164300", accountNumber);
        assertNotEquals(accountNumber, "NL91ABNA0417164300");

        // The fixes: compare as text, or compare with a Utf8.
        assertEquals("NL91ABNA0417164300", accountNumber.toString());
        assertEquals("NL91ABNA0417164300", AccountPrimitives.accountNumberOf(decoded));
        assertEquals(new Utf8("NL91ABNA0417164300"), accountNumber);
    }

    @Test
    void javaStringPropertyMakesTheReaderReturnString() {
        Schema stringSchema = SchemaParser.parseSingle("""
            {"type": "string", "avro.java.string": "String"}
            """);

        Object decoded = AvroBinary.decode(stringSchema, AvroBinary.encode(stringSchema, "NL91"));

        assertInstanceOf(String.class, decoded);
    }

    @Test
    void recordHoldsOnlyTheValues() {
        byte[] bytes = primitives.encode(account);

        assertEquals(
            "24" + HEX.formatHex("NL91ABNA0417164300".getBytes()) // string: length 18, then UTF-8
                + "01"                                            // boolean: true
                + "a413"                                          // int: 1234
                + "80a0d5edee66"                                  // long: 1767225600000
                + "cdcccc3c"                                      // float: 0.025, little-endian
                + "0000000000c39740"                              // double: 1520.75, little-endian
                + "06010203",                                     // bytes: length 3, then the bytes
                                                                  // null: nothing at all
            HEX.formatHex(bytes));
        assertEquals(44, bytes.length);
    }

    @ParameterizedTest(name = "{0} {1} takes {2} byte(s): {3}")
    @CsvSource(delimiter = '|', textBlock = """
        int  | 0           | 1 | 00
        int  | -1          | 1 | 01
        int  | 1           | 1 | 02
        int  | 63          | 1 | 7e
        int  | 64          | 2 | 8001
        int  | 2147483647  | 5 | feffffff0f
        long | 9223372036854775807 | 10 | feffffffffffffffff01
        """)
    void integersAreZigZagVariableLength(String type, String value, int length, String hex) {
        Schema schema = Schema.create(Schema.Type.valueOf(type.toUpperCase()));
        Object datum = type.equals("int") ? Integer.valueOf(value) : Long.valueOf(value);

        byte[] bytes = AvroBinary.encode(schema, datum);

        assertEquals(length, bytes.length);
        assertEquals(hex, HEX.formatHex(bytes));
    }

    @Test
    void floatAndDoubleHaveAFixedSize() {
        assertEquals(4, AvroBinary.encode(Schema.create(Schema.Type.FLOAT), 0.0f).length);
        assertEquals(4, AvroBinary.encode(Schema.create(Schema.Type.FLOAT), Float.MAX_VALUE).length);
        assertEquals(8, AvroBinary.encode(Schema.create(Schema.Type.DOUBLE), 0.0).length);
    }

    @Test
    void nullTakesNoBytes() {
        assertEquals(0, AvroBinary.encode(Schema.create(Schema.Type.NULL), null).length);
    }

    @Test
    void stringLengthCountsUtf8BytesNotCharacters() {
        byte[] bytes = AvroBinary.encode(Schema.create(Schema.Type.STRING), "ä");

        // One character, two UTF-8 bytes: length 2 (zig-zag 04), then c3 a4.
        assertEquals("04c3a4", HEX.formatHex(bytes));
    }
}
