package com.javanibble.module_02.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.javanibble.module_02.support.AvroBinary;

import org.apache.avro.Schema;
import org.apache.avro.UnresolvedUnionException;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 2.4 – collections hold one element type.
 */
class AccountCollectionsTest {

    private static final HexFormat HEX = HexFormat.of();

    private final AccountCollections collections = new AccountCollections();
    private final Schema amountsSchema = collections.schema().getField("recentAmountsInCents").schema();
    private final Schema limitsSchema = collections.schema().getField("dailyLimitsInCents").schema();
    private final Schema attributesSchema = collections.schema().getField("attributes").schema();

    private final GenericRecord activity = collections.create(
        "NL91ABNA0417164300",
        List.of(1250L, -4000L, 99_99L),
        Map.of("atm", 500_00L, "online", 2_500_00L),
        Map.of("segment", "retail", "loyaltyPoints", 1200L, "paperless", true));

    @Test
    void schemaDeclaresOnlyTheElementType() {
        assertEquals(Schema.Type.LONG, amountsSchema.getElementType().getType());
        assertEquals(Schema.Type.LONG, limitsSchema.getValueType().getType());
        assertEquals(Schema.Type.UNION, attributesSchema.getValueType().getType());
    }

    @Test
    void roundTripGivesAnEqualRecord() {
        assertEquals(activity, collections.decode(collections.encode(activity)));
    }

    @Test
    void arrayIsDecodedAsAGenericDataArray() {
        Object amounts = collections.decode(collections.encode(activity)).get("recentAmountsInCents");

        assertInstanceOf(GenericData.Array.class, amounts);
        assertEquals(List.of(1250L, -4000L, 9999L), amounts);
    }

    @Test
    void decodedMapKeysAreUtf8() {
        Map<?, ?> limits = (Map<?, ?>) collections.decode(collections.encode(activity)).get("dailyLimitsInCents");

        assertNull(limits.get("atm"), "a String key finds nothing");
        assertEquals(500_00L, limits.get(new Utf8("atm")));
    }

    @Test
    void lookupThatComparesKeysAsTextWorksBeforeAndAfterDecoding() {
        GenericRecord decoded = collections.decode(collections.encode(activity));

        assertEquals(Optional.of(500_00L), AccountCollections.dailyLimitInCents(activity, "atm"));
        assertEquals(Optional.of(500_00L), AccountCollections.dailyLimitInCents(decoded, "atm"));
        assertEquals(Optional.empty(), AccountCollections.dailyLimitInCents(decoded, "branch"));
    }

    @Test
    void unionValueTypeLetsOneMapHoldMixedTypes() {
        Map<?, ?> attributes = (Map<?, ?>) collections.decode(collections.encode(activity)).get("attributes");

        assertInstanceOf(Utf8.class, attributes.get(new Utf8("segment")));
        assertInstanceOf(Long.class, attributes.get(new Utf8("loyaltyPoints")));
        assertInstanceOf(Boolean.class, attributes.get(new Utf8("paperless")));
    }

    @Test
    void valueOutsideTheUnionFailsWhenWriting() {
        UnresolvedUnionException e = assertThrows(UnresolvedUnionException.class,
            () -> AvroBinary.encode(attributesSchema, Map.of("riskScore", 0.7)));

        assertEquals("Not in union [\"string\",\"long\",\"boolean\"]: java.lang.Double", e.getMessage());
    }

    @Test
    void arrayIsWrittenInBlocksEndedByZero() {
        // Block of 2 items (04), 1250 (c413), -4000 (bf3e), then the end marker (00).
        assertEquals("04c413bf3e00", HEX.formatHex(AvroBinary.encode(amountsSchema, List.of(1250L, -4000L))));
        assertEquals("00", HEX.formatHex(AvroBinary.encode(amountsSchema, List.of())));
    }

    @Test
    void mapIsWrittenAsKeyValuePairsInBlocks() {
        // Block of 1 entry (02), key "atm" (06 61 74 6d), value 50000 (a08d06), end marker (00).
        assertEquals("020661746da08d0600", HEX.formatHex(AvroBinary.encode(limitsSchema, Map.of("atm", 500_00L))));
    }

    @Test
    void nonStringMapKeyIsWrittenAsItsText() {
        byte[] bytes = AvroBinary.encode(limitsSchema, Map.of(1, 5L));

        Map<?, ?> decoded = AvroBinary.decode(limitsSchema, bytes);

        assertEquals(Map.of(new Utf8("1"), 5L), decoded);
    }
}
