package com.javanibble.module_06.section_02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.util.HexFormat;

import org.apache.avro.AvroTypeException;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 6.2 – never store money as {@code double}.
 */
class MoneyCodecTest {

    private final MoneyCodec codec = new MoneyCodec();

    @Test
    void doubleCannotHoldMostDecimalAmountsExactly() {
        assertNotEquals(0.3, 0.1 + 0.2);
        assertEquals("0.1000000000000000055511151231257827021181583404541015625", new BigDecimal(0.1).toPlainString());
    }

    @Test
    void decimalKeepsTheExactAmount() {
        assertEquals(new BigDecimal("1234.50"), codec.decodeAmount(codec.encode(new BigDecimal("1234.50"), "EUR")));
    }

    @Test
    void schemaFixesPrecisionAndScale() {
        assertEquals(12, codec.decimalType().getPrecision());
        assertEquals(2, codec.decimalType().getScale());
    }

    @Test
    void bytesHoldTheUnscaledValue() {
        ByteBuffer raw = codec.decodeRaw(codec.encode(new BigDecimal("1234.50"), "EUR"));
        byte[] unscaled = new byte[raw.remaining()];
        raw.get(unscaled);

        // 1234.50 with scale 2 is stored as the integer 123450, in three bytes: 01 e2 3a.
        assertEquals(new BigInteger("123450"), new BigInteger(unscaled));
        assertEquals("01e23a", HexFormat.of().formatHex(unscaled));
    }

    @Test
    void negativeAmountsUseTwosComplement() {
        // -0.01 is the unscaled -1: one byte, ff.
        assertEquals("02ff" + "06455552", HexFormat.of().formatHex(codec.encode(new BigDecimal("-0.01"), "EUR")));
    }

    @ParameterizedTest(name = "{0} is read back as {1}")
    @CsvSource({
        "1234.5,  1234.50",
        "1234,    1234.00",
        "0.07,    0.07"
    })
    void smallerScaleIsPaddedWithoutChangingTheValue(BigDecimal written, BigDecimal read) {
        BigDecimal decoded = codec.decodeAmount(codec.encode(written, "EUR"));

        assertEquals(read, decoded);
        assertEquals(2, decoded.scale());
    }

    @Test
    void amountThatNeedsRoundingIsRejected() {
        AvroTypeException e = assertThrows(AvroTypeException.class,
            () -> codec.encode(new BigDecimal("1234.505"), "EUR"));

        assertEquals("Cannot encode decimal with scale 3 as scale 2 without rounding in field amount", e.getMessage());
    }

    @Test
    void roundingIsYourDecision() {
        BigDecimal interest = new BigDecimal("1234.505").setScale(2, RoundingMode.HALF_EVEN);

        assertEquals(new BigDecimal("1234.50"), codec.decodeAmount(codec.encode(interest, "EUR")));
    }

    @Test
    void largestAmountThatFitsThePrecision() {
        assertEquals(new BigDecimal("9999999999.99"),
            codec.decodeAmount(codec.encode(new BigDecimal("9999999999.99"), "EUR")));
    }

    @Test
    void amountWithTooManyDigitsIsRejected() {
        AvroTypeException e = assertThrows(AvroTypeException.class,
            () -> codec.encode(new BigDecimal("10000000000.00"), "EUR"));

        assertEquals("Cannot encode decimal with precision 13 as max precision 12 in field amount", e.getMessage());
    }

    @Test
    void decimalWhoseScaleExceedsItsPrecisionIsSilentlyIgnored() {
        assertNull(SchemaParser.parseSingle("""
            {"type": "bytes", "logicalType": "decimal", "precision": 2, "scale": 3}
            """).getLogicalType());
    }
}
