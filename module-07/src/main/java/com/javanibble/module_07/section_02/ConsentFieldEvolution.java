package com.javanibble.module_07.section_02;

import java.util.List;

import com.javanibble.module_07.support.AvroBinary;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 7.2 – adding and removing fields.
 * <p>
 * Defaults make change safe, and the rule depends on who is reading:
 * <ul>
 *   <li><b>Adding a field.</b> A <em>new</em> reader meets old data that lacks
 *       the field, so the new field needs a default ({@code consent-v2.avsc}).
 *       Without one ({@code consent-v2-no-default.avsc}), the read fails.</li>
 *   <li><b>Removing a field.</b> An <em>old</em> reader meets new data that lacks
 *       the field, so the field needs a default in the old schema. Removing
 *       {@code note}, which defaults to {@code null}, is safe ({@code consent-v3.avsc});
 *       removing {@code scope}, which has no default, is not
 *       ({@code consent-v3-no-scope.avsc}).</li>
 * </ul>
 * Defaults are used only by readers. A writer never fills in a missing value
 * (Module 3.2).
 * <p>
 * The two checks below look at field names only. They ignore aliases, which
 * Section 7.3 adds, and types, which Section 7.4 covers. Section 7.6 shows
 * Avro's own, complete check.
 */
public final class ConsentFieldEvolution {

    public static final Schema V1 = Schemas.load("/schemas/consent-v1.avsc");
    public static final Schema V2 = Schemas.load("/schemas/consent-v2.avsc");
    public static final Schema V2_NO_DEFAULT = Schemas.load("/schemas/consent-v2-no-default.avsc");
    public static final Schema V3 = Schemas.load("/schemas/consent-v3.avsc");
    public static final Schema V3_NO_SCOPE = Schemas.load("/schemas/consent-v3-no-scope.avsc");

    /** Creates a consent for any version, filling only the fields that version has. */
    public GenericRecord consent(Schema version, String consentId) {
        GenericRecord consent = new GenericData.Record(version);
        consent.put("consentId", consentId);
        consent.put("customerId", "CUST-7");
        setIfPresent(consent, "scope", "accounts");
        consent.put("maxPayments", 4);
        consent.put("expiresAt", 1_797_327_000_000L);
        setIfPresent(consent, "note", "Budgeting app");
        setIfPresent(consent, "channel", "mobile");
        return consent;
    }

    /** Writes a consent with its own schema and reads it back with another version's. */
    public GenericRecord readAs(GenericRecord written, Schema readerSchema) {
        return AvroBinary.readAs(written, readerSchema);
    }

    /** Fields the newer schema added without a default: the newer reader can't read older data. */
    public static List<String> addedWithoutDefault(Schema older, Schema newer) {
        return newer.getFields().stream()
            .filter(field -> older.getField(field.name()) == null)
            .filter(field -> !field.hasDefaultValue())
            .map(Schema.Field::name)
            .toList();
    }

    /** Fields the newer schema removed that had no default: older readers can't read newer data. */
    public static List<String> removedWithoutDefault(Schema older, Schema newer) {
        return older.getFields().stream()
            .filter(field -> newer.getField(field.name()) == null)
            .filter(field -> !field.hasDefaultValue())
            .map(Schema.Field::name)
            .toList();
    }

    private static void setIfPresent(GenericRecord record, String field, Object value) {
        if (record.getSchema().getField(field) != null) {
            record.put(field, value);
        }
    }
}
