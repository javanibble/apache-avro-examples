package com.javanibble.module_07.section_05;

import static com.javanibble.module_07.section_05.ConsentStatusEvolution.V1;
import static com.javanibble.module_07.section_05.ConsentStatusEvolution.V1_WITH_DEFAULT;
import static com.javanibble.module_07.section_05.ConsentStatusEvolution.V2;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.apache.avro.AvroTypeException;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 7.5 – new values break old readers.
 */
class ConsentStatusEvolutionTest {

    private final ConsentStatusEvolution evolution = new ConsentStatusEvolution();

    @Test
    void oldReaderFailsOnANewSymbol() {
        GenericRecord expired = evolution.statusChange(V2, "C-1", "EXPIRED", null);

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> evolution.readAs(expired, V1));

        assertEquals("No match for EXPIRED", e.getMessage());
    }

    @Test
    void enumDefaultGivesOldReadersAFallback() {
        GenericRecord expired = evolution.statusChange(V2, "C-1", "EXPIRED", null);

        assertEquals("UNKNOWN", evolution.statusAsReadBy(expired, V1_WITH_DEFAULT));
    }

    @Test
    void oldSymbolsStillReadWithoutADefault() {
        // The failure depends on the data: only the new symbol breaks the old reader.
        GenericRecord authorised = evolution.statusChange(V2, "C-1", "AUTHORISED", null);

        assertEquals("AUTHORISED", evolution.statusAsReadBy(authorised, V1));
    }

    @Test
    void symbolsMatchByNameNotPosition() {
        // AUTHORISED is symbol 1 in version 1 but symbol 2 in version 2.
        assertEquals(1, V1.getField("status").schema().getEnumOrdinal("AUTHORISED"));
        assertEquals(2, V2.getField("status").schema().getEnumOrdinal("AUTHORISED"));

        GenericRecord authorised = evolution.statusChange(V1, "C-1", "AUTHORISED", null);

        assertEquals("AUTHORISED", evolution.statusAsReadBy(authorised, V2));
    }

    @Test
    void oldReaderFailsOnANewUnionBranch() {
        GenericRecord byThirdParty = evolution.statusChange(V2, "C-1", "REVOKED",
            evolution.thirdParty("TPP-1", "Budget Co"));

        // The enum default doesn't help: unions have no fallback.
        AvroTypeException e = assertThrows(AvroTypeException.class,
            () -> evolution.readAs(byThirdParty, V1_WITH_DEFAULT));

        assertEquals("Found com.javanibble.consent.ThirdPartyProvider, expecting union[null, string]", e.getMessage());
    }

    @Test
    void oldBranchesStillRead() {
        GenericRecord byCustomer = evolution.statusChange(V2, "C-1", "REVOKED", "CUST-7");

        assertEquals(new Utf8("CUST-7"), evolution.readAs(byCustomer, V1_WITH_DEFAULT).get("changedBy"));
    }

    @Test
    void newReaderReadsOldData() {
        GenericRecord old = evolution.statusChange(V1, "C-1", "REJECTED", "CUST-7");

        GenericRecord upgraded = evolution.readAs(old, V2);

        assertEquals("REJECTED", upgraded.get("status").toString());
        assertEquals(new Utf8("CUST-7"), upgraded.get("changedBy"));
    }
}
