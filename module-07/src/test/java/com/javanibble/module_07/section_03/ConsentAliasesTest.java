package com.javanibble.module_07.section_03;

import static com.javanibble.module_07.section_03.ConsentAliases.ACCOUNT_ACCESS_CONSENT;
import static com.javanibble.module_07.section_03.ConsentAliases.V1;
import static com.javanibble.module_07.section_03.ConsentAliases.V4;
import static com.javanibble.module_07.section_03.ConsentAliases.V4_NO_ALIAS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 7.3 – an alias links a new name to an old one.
 */
class ConsentAliasesTest {

    private final ConsentAliases aliases = new ConsentAliases();

    private static GenericRecord consent(Schema version, String customerField) {
        GenericRecord consent = new GenericData.Record(version);
        consent.put("consentId", "C-1");
        consent.put(customerField, "CUST-7");
        consent.put("scope", "accounts");
        consent.put("maxPayments", 4);
        consent.put("expiresAt", 1_797_327_000_000L);
        if (version.getField("channel") != null) {
            consent.put("channel", "mobile");
        }
        return consent;
    }

    @Test
    void aliasLetsTheNewNameReadTheOldField() {
        GenericRecord upgraded = aliases.readAs(consent(V1, "customerId"), V4);

        assertEquals(new Utf8("CUST-7"), upgraded.get("psuId"));
    }

    @Test
    void renameWithoutAnAliasLooksLikeANewFieldWithoutADefault() {
        GenericRecord old = consent(V1, "customerId");

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> aliases.readAs(old, V4_NO_ALIAS));

        assertEquals("Found com.javanibble.consent.Consent, expecting com.javanibble.consent.Consent, "
            + "missing required field psuId", e.getMessage());
    }

    @Test
    void aliasesRenameTheWriterSchemaBeforeResolving() {
        Schema renamed = ConsentAliases.writerAsSeenBy(V1, V4);

        assertEquals(List.of("consentId", "psuId", "scope", "maxPayments", "expiresAt", "note"),
            renamed.getFields().stream().map(Schema.Field::name).toList());
    }

    @Test
    void oldReaderCannotFindARenamedField() {
        // The alias is in the writer's schema, where readers never look.
        GenericRecord renamed = consent(V4, "psuId");

        AvroTypeException e = assertThrows(AvroTypeException.class, () -> aliases.readAs(renamed, V1));

        assertEquals("Found com.javanibble.consent.Consent, expecting com.javanibble.consent.Consent, "
            + "missing required field customerId", e.getMessage());
    }

    @Test
    void oldReaderWithADefaultReadsTheDefaultInstead() {
        Schema v1WithDefault = SchemaParser.parseSingle(V1.toString().replace(
            "{\"name\":\"customerId\",\"type\":\"string\"}",
            "{\"name\":\"customerId\",\"type\":\"string\",\"default\":\"unknown\"}"));

        GenericRecord seenByOldReader = aliases.readAs(consent(V4, "psuId"), v1WithDefault);

        // No error, but the customer is lost: the old reader can't see psuId.
        assertEquals(new Utf8("unknown"), seenByOldReader.get("customerId"));
    }

    @Test
    void recordsCanBeRenamedWithAnAliasToo() {
        GenericRecord renamed = aliases.readAs(consent(V1, "customerId"), ACCOUNT_ACCESS_CONSENT);

        assertEquals("com.javanibble.consent.AccountAccessConsent", renamed.getSchema().getFullName());
        assertEquals(Set.of("com.javanibble.consent.Consent"), ACCOUNT_ACCESS_CONSENT.getAliases());
        assertEquals(new Utf8("CUST-7"), renamed.get("psuId"));
    }

    @Test
    void aliasesAreKeptInTheParsedSchema() {
        assertEquals(Set.of("customerId"), V4.getField("psuId").aliases());
    }
}
