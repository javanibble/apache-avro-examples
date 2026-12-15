package com.javanibble.module_06.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HexFormat;
import java.util.UUID;

import com.javanibble.module_06.section_04.TransactionIdentifiers.HoldPeriod;
import com.javanibble.module_06.section_04.TransactionIdentifiers.Identifiers;

import org.apache.avro.LogicalTypes;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 6.4 – the same value can have two sizes.
 */
class TransactionIdentifiersTest {

    private static final HexFormat HEX = HexFormat.of();

    private final TransactionIdentifiers identifiers = new TransactionIdentifiers();
    private final UUID transactionId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    @Test
    void bothFormsReadBackAsTheSameUuid() {
        Identifiers decoded = identifiers.decode(identifiers.encode(transactionId, new HoldPeriod(0, 2, 0)));

        assertEquals(transactionId, decoded.idAsString());
        assertEquals(transactionId, decoded.idAsFixed());
    }

    @Test
    void stringFormTakes37Bytes() {
        byte[] bytes = identifiers.encodeField("idAsString", transactionId);

        // A length of 36 (48), then the 36 characters of the text form.
        assertEquals(37, bytes.length);
        assertEquals("48" + HEX.formatHex(transactionId.toString().getBytes()), HEX.formatHex(bytes));
    }

    @Test
    void fixedFormTakes16Bytes() {
        byte[] bytes = identifiers.encodeField("idAsFixed", transactionId);

        // The raw 128 bits, which is the text form without the dashes.
        assertEquals(16, bytes.length);
        assertEquals(transactionId.toString().replace("-", ""), HEX.formatHex(bytes));
    }

    @Test
    void uuidOnAFixedOfTheWrongSizeIsSilentlyIgnored() {
        assertNull(SchemaParser.parseSingle("""
            {"type": "fixed", "name": "Uuid15", "size": 15, "logicalType": "uuid"}
            """).getLogicalType());
    }

    @Test
    void durationKeepsMonthsDaysAndMillisecondsApart() {
        HoldPeriod holdPeriod = new HoldPeriod(1, 2, 3_600_000);

        assertEquals(holdPeriod, identifiers.decode(identifiers.encode(transactionId, holdPeriod)).holdPeriod());
    }

    @Test
    void durationIsThreeLittleEndianNumbers() {
        byte[] bytes = identifiers.encode(transactionId, new HoldPeriod(1, 2, 3_600_000));
        String lastTwelve = HEX.formatHex(bytes, bytes.length - 12, bytes.length);

        // months = 1, days = 2, milliseconds = 3,600,000 (one hour = 0x0036ee80).
        assertEquals("01000000" + "02000000" + "80ee3600", lastTwelve);
    }

    @Test
    void durationIsAFixedOfTwelveBytes() {
        var duration = identifiers.schema().getField("holdPeriod").schema();

        assertEquals(12, duration.getFixedSize());
        assertEquals(LogicalTypes.duration(), duration.getLogicalType());
    }

    @Test
    void durationPartsCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new HoldPeriod(0, -1, 0));
    }

    @Test
    void wholeRecordIsBothIdsPlusTheDuration() {
        assertEquals(37 + 16 + 12, identifiers.encode(transactionId, new HoldPeriod(0, 0, 0)).length);
    }
}
