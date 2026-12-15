package com.javanibble.module_01.section_06;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javanibble.module_01.section_01.CustomerSchema;
import com.javanibble.module_01.section_02.CustomerRecordFactory;
import com.javanibble.module_01.section_03.CustomerBinaryCodec;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 1.6 – Avro JSON is not ordinary JSON.
 * <p>
 * The same customer records as in Section 1.3, encoded as Avro JSON.
 */
class CustomerJsonCodecTest {

    private final Schema schema = CustomerSchema.load();
    private final CustomerRecordFactory factory = new CustomerRecordFactory(schema);
    private final CustomerJsonCodec codec = new CustomerJsonCodec(schema);

    private final GenericRecord ann =
        factory.create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true);
    private final GenericRecord annie =
        factory.create("C-1001", "Ann Smith", "ann@example.com", "Annie", 1990, true);

    @Test
    void nullUnionValueIsAPlainNull() {
        assertEquals(
            "{\"customerId\":\"C-1001\",\"fullName\":\"Ann Smith\",\"email\":\"ann@example.com\","
                + "\"preferredName\":null,\"yearOfBirth\":1990,\"marketingConsent\":true}",
            codec.toJson(ann));
    }

    @Test
    void nonNullUnionValueIsWrappedWithItsType() {
        assertTrue(codec.toJson(annie).contains("\"preferredName\":{\"string\":\"Annie\"}"));
    }

    @Test
    void prettyOutputIsIndented() {
        String json = codec.toJson(annie, true);

        assertTrue(json.contains("\n  \"fullName\" : \"Ann Smith\",\n"));
        assertTrue(json.contains("\"preferredName\" : {\n    \"string\" : \"Annie\"\n  }"));
    }

    @Test
    void roundTripGivesAnEqualRecord() {
        assertEquals(ann, codec.fromJson(codec.toJson(ann)));
        assertEquals(annie, codec.fromJson(codec.toJson(annie)));
    }

    @Test
    void ordinaryJsonWithAnUnwrappedUnionIsRejected() {
        String ordinaryJson = """
            {"customerId": "C-1001", "fullName": "Ann Smith", "email": "ann@example.com",
             "preferredName": "Annie", "yearOfBirth": 1990, "marketingConsent": true}
            """;

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> codec.fromJson(ordinaryJson));

        assertEquals("Expected start-union. Got VALUE_STRING", e.getMessage());
    }

    @Test
    void missingFieldIsRejectedEvenThoughItHasADefault() {
        String withoutPreferredName = """
            {"customerId": "C-1001", "fullName": "Ann Smith", "email": "ann@example.com",
             "yearOfBirth": 1990, "marketingConsent": true}
            """;

        // The decoder follows the schema field by field; defaults only apply during schema resolution (Module 7).
        assertThrows(AvroTypeException.class, () -> codec.fromJson(withoutPreferredName));
    }

    @Test
    void jsonIsMuchLargerThanBinary() {
        int jsonSize = codec.toJson(ann).length();
        int binarySize = new CustomerBinaryCodec(schema).encode(ann).length;

        assertEquals(136, jsonSize);
        assertEquals(37, binarySize);
    }
}
