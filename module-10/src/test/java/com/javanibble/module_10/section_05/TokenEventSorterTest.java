package com.javanibble.module_10.section_05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 10.5 – Avro can compare encoded data.
 */
class TokenEventSorterTest {

    private final TokenEventSorter sorter = new TokenEventSorter();
    private final Instant nine = Instant.parse("2026-12-15T09:00:00Z");
    private final Instant ten = Instant.parse("2026-12-15T10:00:00Z");

    private List<String> sortedEventIds(GenericRecord... keys) {
        List<byte[]> encoded = List.of(keys).stream().map(sorter::encode).toList();
        return sorter.sort(encoded).stream().map(bytes -> sorter.decode(bytes).get("eventId").toString()).toList();
    }

    @Test
    void sortsByClientThenNewestFirst() {
        List<String> order = sortedEventIds(
            sorter.key("wallet-app", nine, "W-9"),
            sorter.key("budget-app", nine, "B-9"),
            sorter.key("budget-app", ten, "B-10"));

        assertEquals(List.of("B-10", "B-9", "W-9"), order);
    }

    @Test
    void ignoredFieldDoesNotCount() {
        byte[] first = sorter.encode(sorter.key("budget-app", nine, "E-1"));
        byte[] second = sorter.encode(sorter.key("budget-app", nine, "E-2"));

        assertEquals(0, TokenEventSorter.compare(first, second));
    }

    @Test
    void ignoredFieldDoesNotCountInEqualsEither() {
        GenericRecord first = sorter.key("budget-app", nine, "E-1");
        GenericRecord second = sorter.key("budget-app", nine, "E-2");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void binaryCompareAgreesWithComparingObjects() {
        GenericRecord budget = sorter.key("budget-app", nine, "B");
        GenericRecord wallet = sorter.key("wallet-app", ten, "W");

        int objects = Integer.signum(GenericData.get().compare(budget, wallet, TokenEventSorter.KEY));
        int bytes = Integer.signum(TokenEventSorter.compare(sorter.encode(budget), sorter.encode(wallet)));

        assertEquals(objects, bytes);
        assertEquals(-1, bytes);
    }

    @Test
    void stringsCompareByTheirBytes() {
        // UTF-8 byte order, not alphabetical: every capital comes before every small letter.
        byte[] capital = sorter.encode(sorter.key("Zeta", nine, "Z"));
        byte[] small = sorter.encode(sorter.key("alpha", nine, "a"));

        assertTrue(TokenEventSorter.compare(capital, small) < 0);
    }

    @Test
    void tokenEventsCanBeKeyedForSorting() {
        assertEquals(sorter.key("budget-app", TokenEvents.ISSUED_AT, "E-1"), sorter.keyOf(TokenEvents.issued("E-1")));
    }

    @Test
    void mapsCannotBeCompared() {
        TokenEvent issued = TokenEvents.issued("E-1");
        TokenEvent copy = TokenEvent.newBuilder(issued).build();

        // Every field before attributes is equal, so the comparison reaches the map.
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class, () -> issued.compareTo(copy));

        assertEquals("Can't compare maps!", e.getMessage());
        assertEquals(issued, copy, "equals still works");
    }
}
