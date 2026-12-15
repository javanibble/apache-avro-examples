package com.javanibble.module_07.section_06;

import static org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType.MISSING_ENUM_SYMBOLS;
import static org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType.MISSING_UNION_BRANCH;
import static org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType.NAME_MISMATCH;
import static org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType.READER_FIELD_MISSING_DEFAULT_VALUE;
import static org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType.TYPE_MISMATCH;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.javanibble.module_07.section_04.ConsentTypePromotion;
import com.javanibble.module_07.section_06.ConsentCompatibilityChecker.Problem;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 7.6 – test compatibility in the build.
 */
class ConsentCompatibilityCheckerTest {

    private static final Schema V1 = Schemas.load("/schemas/consent-v1.avsc");
    private static final Schema V2 = Schemas.load("/schemas/consent-v2.avsc");
    private static final Schema V3 = Schemas.load("/schemas/consent-v3.avsc");
    private static final Schema V4 = Schemas.load("/schemas/consent-v4.avsc");

    private final ConsentCompatibilityChecker checker = new ConsentCompatibilityChecker();

    @Test
    void consentHistoryIsBackwardCompatible() {
        // The check a build would run on every change: each version reads the one before.
        assertEquals(List.of(), checker.checkHistory(List.of(V1, V2, V3, V4)));
    }

    @Test
    void reportsAMissingDefaultWithItsLocation() {
        List<Problem> problems = checker.problems(Schemas.load("/schemas/consent-v2-no-default.avsc"), V1);

        assertEquals(List.of(new Problem(READER_FIELD_MISSING_DEFAULT_VALUE, "/fields/6", "channel")), problems);
    }

    @Test
    void reportsEveryProblemAtOnce() {
        // A reader stops at the first problem in the data. The checker finds them all from the schemas.
        List<Problem> problems = checker.problems(
            Schemas.load("/schemas/consent-status-v1.avsc"), Schemas.load("/schemas/consent-status-v2.avsc"));

        assertEquals(List.of(
            new Problem(MISSING_ENUM_SYMBOLS, "/fields/1/type/symbols", "[EXPIRED, UNKNOWN]"),
            new Problem(MISSING_UNION_BRANCH, "/fields/2/type/2", "reader union lacking writer type: RECORD")),
            problems);
    }

    @Test
    void enumDefaultRemovesTheEnumProblemButNotTheUnionOne() {
        List<Problem> problems = checker.problems(
            Schemas.load("/schemas/consent-status-v1-with-default.avsc"),
            Schemas.load("/schemas/consent-status-v2.avsc"));

        assertEquals(List.of(MISSING_UNION_BRANCH), problems.stream().map(Problem::type).toList());
    }

    @Test
    void reportsANarrowingType() {
        List<Problem> problems = checker.problems(
            ConsentTypePromotion.limitSchema(Schema.Type.INT), ConsentTypePromotion.limitSchema(Schema.Type.LONG));

        assertEquals(List.of(new Problem(TYPE_MISMATCH, "/fields/0/type",
            "reader type: INT not compatible with writer type: LONG")), problems);
    }

    @Test
    void reportsARecordNameMismatch() {
        // Stricter than the Java decoder in Section 7.1, which ignores record names.
        Schema otherName = SchemaParser.parseSingle("""
            {"type": "record", "name": "Other", "namespace": "com.javanibble.consent",
             "fields": [{"name": "consentId", "type": "string"}]}
            """);

        assertEquals(List.of(new Problem(NAME_MISMATCH, "/name", "expected: com.javanibble.consent.Consent")),
            checker.problems(otherName, V1));
    }

    @Test
    void compatibilityHasADirection() {
        assertTrue(checker.canRead(V4, V1), "version 4 reads version 1 through the alias");
        assertFalse(checker.canRead(V1, V4), "version 1 can't find customerId in version 4 data");
    }

    @Test
    void historyCheckNamesTheVersionsInvolved() {
        // Going back from the rename: version 1 is now the newer schema and can't find customerId.
        assertEquals(List.of("version 2 can't read version 1: READER_FIELD_MISSING_DEFAULT_VALUE at /fields/1: customerId"),
            checker.checkHistory(List.of(V4, V1)));
    }
}
