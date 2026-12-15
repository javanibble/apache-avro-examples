package com.javanibble.module_07.section_02;

import static com.javanibble.module_07.section_02.ConsentFieldEvolution.V1;
import static com.javanibble.module_07.section_02.ConsentFieldEvolution.V2;
import static com.javanibble.module_07.section_02.ConsentFieldEvolution.V2_NO_DEFAULT;
import static com.javanibble.module_07.section_02.ConsentFieldEvolution.V3;
import static com.javanibble.module_07.section_02.ConsentFieldEvolution.V3_NO_SCOPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.apache.avro.AvroTypeException;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 7.2 – defaults make change safe.
 */
class ConsentFieldEvolutionTest {

    private final ConsentFieldEvolution evolution = new ConsentFieldEvolution();

    @Test
    void newReaderFillsAnAddedFieldFromItsDefault() {
        GenericRecord upgraded = evolution.readAs(evolution.consent(V1, "C-1"), V2);

        assertEquals(new Utf8("api"), upgraded.get("channel"));
        assertEquals(new Utf8("CUST-7"), upgraded.get("customerId"));
    }

    @Test
    void defaultIsUsedOnlyWhenTheWriterHadNoValue() {
        GenericRecord current = evolution.readAs(evolution.consent(V2, "C-2"), V2);

        assertEquals(new Utf8("mobile"), current.get("channel"));
    }

    @Test
    void addedFieldWithoutADefaultBreaksNewReaders() {
        GenericRecord old = evolution.consent(V1, "C-1");

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> evolution.readAs(old, V2_NO_DEFAULT));

        assertEquals("Found com.javanibble.consent.Consent, expecting com.javanibble.consent.Consent, "
            + "missing required field channel", e.getMessage());
    }

    @Test
    void oldReaderIgnoresAnAddedField() {
        GenericRecord seenByOldReader = evolution.readAs(evolution.consent(V2, "C-2"), V1);

        assertNull(seenByOldReader.getSchema().getField("channel"));
        assertEquals(new Utf8("accounts"), seenByOldReader.get("scope"));
    }

    @Test
    void oldReaderFillsARemovedFieldFromItsOwnDefault() {
        GenericRecord seenByOldReader = evolution.readAs(evolution.consent(V3, "C-3"), V1);

        assertNull(seenByOldReader.get("note"));
    }

    @Test
    void removedFieldWithoutADefaultBreaksOldReaders() {
        GenericRecord withoutScope = evolution.consent(V3_NO_SCOPE, "C-3");

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> evolution.readAs(withoutScope, V1));

        assertEquals("Found com.javanibble.consent.Consent, expecting com.javanibble.consent.Consent, "
            + "missing required field scope", e.getMessage());
    }

    @Test
    void checkFindsAddedFieldsWithoutDefaults() {
        assertEquals(List.of(), ConsentFieldEvolution.addedWithoutDefault(V1, V2));
        assertEquals(List.of("channel"), ConsentFieldEvolution.addedWithoutDefault(V1, V2_NO_DEFAULT));
    }

    @Test
    void checkFindsRemovedFieldsWithoutDefaults() {
        assertEquals(List.of(), ConsentFieldEvolution.removedWithoutDefault(V2, V3));
        assertEquals(List.of("scope"), ConsentFieldEvolution.removedWithoutDefault(V2, V3_NO_SCOPE));
    }

    @Test
    void writerDoesNotUseDefaults() {
        GenericRecord missingChannel = evolution.consent(V2, "C-2");
        missingChannel.put("channel", null);

        assertThrows(NullPointerException.class, () -> evolution.readAs(missingChannel, V2));
    }
}
