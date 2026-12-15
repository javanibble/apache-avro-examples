package com.javanibble.module_02.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HexFormat;
import java.util.List;

import com.javanibble.module_02.support.AvroBinary;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Module 2.3 – an enum is written as a position.
 */
class AccountStatusEnumTest {

    private static final HexFormat HEX = HexFormat.of();

    private final AccountStatusEnum statuses = new AccountStatusEnum();

    @Test
    void enumListsItsSymbolsInOrder() {
        assertEquals(List.of("PENDING", "ACTIVE", "FROZEN", "CLOSED"), statuses.symbols());
        assertEquals("com.javanibble.accounts.AccountStatus", statuses.statusSchema().getFullName());
    }

    @ParameterizedTest(name = "{0} is index {1}, written as {2}")
    @CsvSource({
        "PENDING, 0, 00",
        "ACTIVE,  1, 02",
        "FROZEN,  2, 04",
        "CLOSED,  3, 06"
    })
    void symbolIsWrittenAsItsIndex(String symbol, int index, String hex) {
        assertEquals(index, statuses.indexOf(symbol));
        assertEquals(hex, HEX.formatHex(AvroBinary.encode(statuses.statusSchema(),
            new GenericData.EnumSymbol(statuses.statusSchema(), symbol))));
    }

    @Test
    void symbolNameIsNotInTheBytes() {
        byte[] bytes = statuses.encode(statuses.create("A", "ACTIVE"));

        // "A" as a string (02 41), then ACTIVE as index 1 (02).
        assertEquals("024102", HEX.formatHex(bytes));
    }

    @Test
    void decodedValueIsAnEnumSymbolNotAString() {
        Object status = statuses.decode(statuses.encode(statuses.create("A", "ACTIVE"))).get("status");

        assertInstanceOf(GenericData.EnumSymbol.class, status);
        assertNotEquals("ACTIVE", status);
        assertEquals("ACTIVE", status.toString());
    }

    @Test
    void reorderingSymbolsChangesWhatTheBytesMean() {
        byte[] bytes = statuses.encode(statuses.create("A", "ACTIVE"));
        Schema reordered = SchemaParser.parseSingle(statuses.changeSchema().toString()
            .replace("[\"PENDING\",\"ACTIVE\",\"FROZEN\",\"CLOSED\"]", "[\"PENDING\",\"FROZEN\",\"ACTIVE\",\"CLOSED\"]"));

        // Read without the writer's schema, as in Module 1.4: index 1 is now FROZEN.
        GenericRecord misread = AvroBinary.decode(reordered, bytes);

        assertEquals("FROZEN", misread.get("status").toString());
    }

    @Test
    void unknownSymbolFailsWhenWriting() {
        GenericRecord change = statuses.create("A", "DORMANT");

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> statuses.encode(change));

        assertEquals(
            "enum value 'DORMANT' is not in the enum symbol set: [PENDING, ACTIVE, FROZEN, CLOSED] at AccountStatusChange.status",
            e.getMessage());
    }

    @Test
    void plainStringIsNotAnEnumValue() {
        GenericRecord change = statuses.create("A", "ACTIVE");
        change.put("status", "ACTIVE");

        assertThrows(AvroTypeException.class, () -> statuses.encode(change));
    }

    @Test
    void symbolsMustBeValidNames() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> SchemaParser.parseSingle("""
            {"type": "enum", "name": "AccountStatus", "symbols": ["ACTIVE", "ON-HOLD"]}
            """));

        assertEquals("Illegal character in: ON-HOLD", e.getMessage());
    }

    @Test
    void symbolsMustBeUnique() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> SchemaParser.parseSingle("""
            {"type": "enum", "name": "AccountStatus", "symbols": ["ACTIVE", "ACTIVE"]}
            """));

        assertEquals("Duplicate enum symbol: ACTIVE", e.getMessage());
    }
}
