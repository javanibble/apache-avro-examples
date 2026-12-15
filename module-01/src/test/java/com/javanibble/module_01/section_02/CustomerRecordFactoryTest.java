package com.javanibble.module_01.section_02;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.javanibble.module_01.section_01.CustomerSchema;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 1.2 – generic records need no generated classes.
 * <p>
 * A {@link GenericRecord} behaves like a map limited to the fields of its schema.
 */
class CustomerRecordFactoryTest {

    private final CustomerRecordFactory factory = new CustomerRecordFactory(CustomerSchema.load());

    private final GenericRecord ann =
        factory.create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true);

    @Test
    void valuesAreReadByFieldName() {
        assertAll(
            () -> assertEquals("C-1001", ann.get("customerId")),
            () -> assertEquals("Ann Smith", ann.get("fullName")),
            () -> assertEquals("ann@example.com", ann.get("email")),
            () -> assertNull(ann.get("preferredName")),
            () -> assertEquals(1990, ann.get("yearOfBirth")),
            () -> assertEquals(true, ann.get("marketingConsent"))
        );
    }

    @Test
    void valuesAreAlsoReadByPosition() {
        assertEquals("C-1001", ann.get(0));
        assertEquals(1990, ann.get(4));
    }

    @Test
    void recordKnowsItsSchema() {
        assertSame(factory.schema(), ann.getSchema());
    }

    @Test
    void settingAnUnknownFieldThrows() {
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> ann.put("nickname", "Annie"));

        assertEquals("Not a valid schema field: nickname", e.getMessage());
    }

    @Test
    void readingAnUnknownFieldAlsoThrows() {
        assertThrows(AvroRuntimeException.class, () -> ann.get("nickname"));
    }

    @Test
    void recordsWithTheSameValuesAreEqual() {
        GenericRecord sameAnn = factory.create("C-1001", "Ann Smith", "ann@example.com", null, 1990, true);
        GenericRecord otherAnn = factory.create("C-1001", "Ann Smith", "ann@example.com", "Annie", 1990, true);

        assertEquals(ann, sameAnn);
        assertNotEquals(ann, otherAnn);
    }

    @Test
    void toStringPrintsEveryFieldAsJson() {
        assertEquals(
            "{\"customerId\": \"C-1001\", \"fullName\": \"Ann Smith\", \"email\": \"ann@example.com\", "
                + "\"preferredName\": null, \"yearOfBirth\": 1990, \"marketingConsent\": true}",
            ann.toString());
    }

    @Test
    void putDoesNotCheckTheValueType() {
        // Accepted here; the mistake is only caught when the record is written (Section 1.3).
        ann.put("yearOfBirth", "1990");

        assertEquals("1990", ann.get("yearOfBirth"));
    }
}
