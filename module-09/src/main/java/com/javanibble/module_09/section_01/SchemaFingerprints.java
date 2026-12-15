package com.javanibble.module_09.section_01;

import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.apache.avro.Schema;
import org.apache.avro.SchemaNormalization;

/**
 * Module 9.1 – canonical form and fingerprints.
 * <p>
 * A fingerprint identifies a schema. {@link SchemaNormalization} first reduces a
 * schema to its <em>Parsing Canonical Form</em>: only what decides how the bytes
 * are read is kept. It
 * <ul>
 *   <li>removes {@code doc}, {@code default}, {@code aliases}, logical types and
 *       every other property, such as {@code avro.java.string};</li>
 *   <li>replaces short names with full names, and removes {@code namespace};</li>
 *   <li>puts each object's attributes in a fixed order and removes whitespace.</li>
 * </ul>
 * It then hashes that text. Schemas with the same canonical form read the same
 * bytes in the same way, so they share a fingerprint, even if their defaults or
 * documentation differ.
 * <p>
 * Avro's own 64-bit fingerprint uses CRC-64-AVRO, which single-object encoding
 * (Section 9.2) puts in every message. {@code MD5} and {@code SHA-256} are also
 * available, for fewer collisions.
 * <p>
 * The catch: because logical types are removed, a change from
 * {@code timestamp-millis} to {@code timestamp-micros} keeps the fingerprint,
 * although the same number now means a different time.
 */
public final class SchemaFingerprints {

    private SchemaFingerprints() {
    }

    /** The schema's Parsing Canonical Form. */
    public static String canonicalForm(Schema schema) {
        return SchemaNormalization.toParsingForm(schema);
    }

    /** The 64-bit CRC-64-AVRO fingerprint of the canonical form. */
    public static long fingerprint64(Schema schema) {
        return SchemaNormalization.parsingFingerprint64(schema);
    }

    /** The fingerprint with another algorithm, such as {@code MD5} or {@code SHA-256}, in hexadecimal. */
    public static String fingerprint(String algorithm, Schema schema) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(SchemaNormalization.parsingFingerprint(algorithm, schema));
    }

    /** Whether two schemas read bytes in the same way. */
    public static boolean sameFingerprint(Schema first, Schema second) {
        return fingerprint64(first) == fingerprint64(second);
    }
}
