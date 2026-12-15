package com.javanibble.module_06.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.HexFormat;

import org.apache.avro.LogicalTypes;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 6.1 – a logical type adds meaning to a basic type.
 */
class ValueDateCodecTest {

    private final ValueDateCodec codec = new ValueDateCodec();

    @Test
    void dateIsAnIntWithALogicalType() {
        Schema valueDate = codec.schema().getField("valueDate").schema();

        assertEquals(Schema.Type.INT, valueDate.getType());
        assertEquals(LogicalTypes.date(), valueDate.getLogicalType());
    }

    @Test
    void conversionTurnsTheIntIntoALocalDate() {
        LocalDate decoded = codec.decodeValueDate(codec.encode("T-1", LocalDate.of(2026, 12, 15)));

        assertEquals(LocalDate.of(2026, 12, 15), decoded);
    }

    @Test
    void readerWithoutTheConversionStillReadsTheInt() {
        Object raw = codec.decodeRaw(codec.encode("T-1", LocalDate.of(2026, 12, 15)));

        assertInstanceOf(Integer.class, raw);
        assertEquals(20_802, raw);
    }

    @ParameterizedTest(name = "{0} is day {1}")
    @CsvSource({
        "1970-01-01, 0",
        "1970-01-02, 1",
        "1969-07-20, -165",
        "2026-12-15, 20802"
    })
    void dateIsDaysSince1970(LocalDate date, int days) {
        assertEquals(days, codec.decodeRaw(codec.encode("T-1", date)));
    }

    @Test
    void bytesAreJustTheInt() {
        // "T-1" (06 54 2d 31), then 20802 as a zig-zag varint (84 c5 02).
        assertEquals("06542d31" + "84c502", HexFormat.of().formatHex(codec.encode("T-1", LocalDate.of(2026, 12, 15))));
    }

    @Test
    void schemaWithoutTheLogicalTypeReadsTheSameBytes() {
        Schema plain = SchemaParser.parseSingle(codec.schema().toString().replace(",\"logicalType\":\"date\"", ""));

        assertNull(plain.getField("valueDate").schema().getLogicalType());
        assertEquals(codec.schema().getField("valueDate").schema().getType(), plain.getField("valueDate").schema().getType());
    }

    @Test
    void invalidLogicalTypeIsSilentlyIgnored() {
        Schema dateOnAString = SchemaParser.parseSingle("""
            {"type": "string", "logicalType": "date"}
            """);

        assertNull(dateOnAString.getLogicalType(), "no error: the field is simply a string");
        assertEquals("date", dateOnAString.getProp("logicalType"));
    }

    @Test
    void unknownLogicalTypeIsAlsoIgnored() {
        Schema unknown = SchemaParser.parseSingle("""
            {"type": "string", "logicalType": "bic"}
            """);

        assertNull(unknown.getLogicalType());
    }
}
