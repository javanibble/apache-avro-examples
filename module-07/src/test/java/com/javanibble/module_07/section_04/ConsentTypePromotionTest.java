package com.javanibble.module_07.section_04;

import static org.apache.avro.Schema.Type.BYTES;
import static org.apache.avro.Schema.Type.DOUBLE;
import static org.apache.avro.Schema.Type.FLOAT;
import static org.apache.avro.Schema.Type.INT;
import static org.apache.avro.Schema.Type.LONG;
import static org.apache.avro.Schema.Type.STRING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 7.4 – types can only widen.
 */
class ConsentTypePromotionTest {

    private final ConsentTypePromotion promotion = new ConsentTypePromotion();

    @Test
    void intIsReadAsLongFloatOrDouble() {
        assertEquals(4L, promotion.promote(4, INT, LONG));
        assertEquals(4.0f, promotion.promote(4, INT, FLOAT));
        assertEquals(4.0, promotion.promote(4, INT, DOUBLE));
    }

    @Test
    void longIsNotReadAsInt() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> promotion.promote(4L, LONG, INT));

        // Even though 4 fits: the rule depends on the types, not the value.
        assertEquals("Found long, expecting int", e.getMessage());
    }

    @Test
    void doubleIsNotReadAsFloat() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> promotion.promote(0.5, DOUBLE, FLOAT));

        assertEquals("Found double, expecting float", e.getMessage());
    }

    @Test
    void stringAndBytesConvertBothWays() {
        ByteBuffer asBytes = (ByteBuffer) promotion.promote("accounts", STRING, BYTES);

        assertEquals("accounts", StandardCharsets.UTF_8.decode(asBytes).toString());
        assertEquals(new Utf8("accounts"),
            promotion.promote(ByteBuffer.wrap("accounts".getBytes(StandardCharsets.UTF_8)), BYTES, STRING));
    }

    @Test
    void numbersAreNotPromotedToStrings() {
        assertThrows(AvroTypeException.class, () -> promotion.promote(4, INT, STRING));
    }

    @Test
    void wideningCanStillLoseDigits() {
        long large = 9_007_199_254_740_993L; // 2^53 + 1, which a double can't hold.

        assertEquals(9_007_199_254_740_992.0, promotion.promote(large, LONG, DOUBLE));
        assertEquals(promotion.promote(large - 1, LONG, DOUBLE), promotion.promote(large, LONG, DOUBLE));
    }

    @Test
    void floatReadAsDoubleShowsItsBinaryValue() {
        assertEquals(0.10000000149011612, promotion.promote(0.1f, FLOAT, DOUBLE));
    }

    @ParameterizedTest(name = "{0} read as {1}: {2}")
    @CsvSource({
        "INT,    LONG,   true",
        "INT,    FLOAT,  true",
        "INT,    DOUBLE, true",
        "LONG,   FLOAT,  true",
        "LONG,   DOUBLE, true",
        "FLOAT,  DOUBLE, true",
        "STRING, BYTES,  true",
        "BYTES,  STRING, true",
        "LONG,   INT,    false",
        "DOUBLE, FLOAT,  false",
        "FLOAT,  LONG,   false",
        "INT,    STRING, false",
        "BOOLEAN, INT,   false"
    })
    void promotionRules(Schema.Type writer, Schema.Type reader, boolean allowed) {
        assertEquals(allowed, ConsentTypePromotion.canPromote(writer, reader));
    }
}
