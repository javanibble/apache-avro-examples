package com.javanibble.module_07.section_06;

import java.util.ArrayList;
import java.util.List;

import org.apache.avro.Schema;
import org.apache.avro.SchemaCompatibility;
import org.apache.avro.SchemaCompatibility.Incompatibility;
import org.apache.avro.SchemaCompatibility.SchemaCompatibilityType;
import org.apache.avro.SchemaCompatibility.SchemaIncompatibilityType;

/**
 * Module 7.6 – checking compatibility.
 * <p>
 * Test compatibility in the build, not in production.
 * {@link SchemaCompatibility#checkReaderWriterCompatibility(Schema, Schema)}
 * compares two schemas without any data, and reports <em>every</em> problem
 * at once. Each {@link Incompatibility} has:
 * <ul>
 *   <li>a type, such as {@code READER_FIELD_MISSING_DEFAULT_VALUE},
 *       {@code TYPE_MISMATCH}, {@code MISSING_ENUM_SYMBOLS},
 *       {@code MISSING_UNION_BRANCH} or {@code NAME_MISMATCH};</li>
 *   <li>a location, a JSON Pointer into the reader's schema such as
 *       {@code /fields/1/type/symbols};</li>
 *   <li>a short message, such as the missing field's name.</li>
 * </ul>
 * Note the argument order: reader first, then writer. Compatibility has a
 * direction, and "can version 4 read version 1?" is a different question from
 * "can version 1 read version 4?".
 */
public final class ConsentCompatibilityChecker {

    /** One reason a reader can't read a writer's data. */
    public record Problem(SchemaIncompatibilityType type, String location, String message) {

        @Override
        public String toString() {
            return type + " at " + location + ": " + message;
        }
    }

    /** Whether the reader can read everything the writer can write. */
    public boolean canRead(Schema reader, Schema writer) {
        return SchemaCompatibility.checkReaderWriterCompatibility(reader, writer).getType()
            == SchemaCompatibilityType.COMPATIBLE;
    }

    /** Every reason the reader can't read the writer's data; empty if it can. */
    public List<Problem> problems(Schema reader, Schema writer) {
        return SchemaCompatibility.checkReaderWriterCompatibility(reader, writer)
            .getResult().getIncompatibilities().stream()
            .map(i -> new Problem(i.getType(), i.getLocation(), i.getMessage()))
            .toList();
    }

    /**
     * Checks a schema history, oldest first: each version must read data written
     * by the version before it. Returns one line per problem, so a build can
     * print them all and fail.
     */
    public List<String> checkHistory(List<Schema> versions) {
        List<String> report = new ArrayList<>();
        for (int i = 1; i < versions.size(); i++) {
            for (Problem problem : problems(versions.get(i), versions.get(i - 1))) {
                report.add("version " + (i + 1) + " can't read version " + i + ": " + problem);
            }
        }
        return report;
    }
}
