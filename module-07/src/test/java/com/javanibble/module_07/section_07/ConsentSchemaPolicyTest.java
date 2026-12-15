package com.javanibble.module_07.section_07;

import static com.javanibble.module_07.section_07.ConsentSchemaPolicy.Policy.BACKWARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.javanibble.module_07.section_07.ConsentSchemaPolicy.Policy;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.SchemaValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Module 7.7 – the policy decides who upgrades first.
 */
class ConsentSchemaPolicyTest {

    private static final Schema VERSION_1 = Schemas.load("/schemas/policy/consent-1.avsc");
    private static final Schema VERSION_2 = Schemas.load("/schemas/policy/consent-2.avsc");
    private static final List<Schema> HISTORY = List.of(VERSION_1, VERSION_2);

    private final ConsentSchemaPolicy policy = new ConsentSchemaPolicy();

    private static Schema candidate(String name) {
        return Schemas.load("/schemas/policy/" + name + ".avsc");
    }

    @ParameterizedTest
    @EnumSource(Policy.class)
    void fieldAddedWithADefaultPassesEveryPolicy(Policy rule) {
        assertTrue(policy.allows(rule, VERSION_2, List.of(VERSION_1)));
    }

    @ParameterizedTest(name = "{0} under {1}: {2}")
    @CsvSource({
        // Adds a required field: old readers ignore it, but it can't read old data.
        "consent-3-adds-region,       BACKWARD,            false",
        "consent-3-adds-region,       BACKWARD_TRANSITIVE, false",
        "consent-3-adds-region,       FORWARD,             true",
        "consent-3-adds-region,       FORWARD_TRANSITIVE,  true",
        "consent-3-adds-region,       FULL,                false",
        "consent-3-adds-region,       FULL_TRANSITIVE,     false",
        // Removes a required field: it reads old data, but old readers need the field.
        "consent-3-drops-customer,    BACKWARD,            true",
        "consent-3-drops-customer,    BACKWARD_TRANSITIVE, true",
        "consent-3-drops-customer,    FORWARD,             false",
        "consent-3-drops-customer,    FORWARD_TRANSITIVE,  false",
        "consent-3-drops-customer,    FULL,                false",
        "consent-3-drops-customer,    FULL_TRANSITIVE,     false"
    })
    void policyDecidesWhoUpgradesFirst(String name, Policy rule, boolean allowed) {
        assertEquals(allowed, policy.allows(rule, candidate(name), HISTORY));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "BACKWARD,            true",
        "BACKWARD_TRANSITIVE, false",
        "FORWARD,             true",
        "FORWARD_TRANSITIVE,  true",
        "FULL,                true",
        "FULL_TRANSITIVE,     false"
    })
    void transitivePoliciesCheckEveryVersion(Policy rule, boolean allowed) {
        // Requiring the channel is fine against version 2, which always writes it,
        // but not against version 1 data, which has no channel.
        assertEquals(allowed, policy.allows(rule, candidate("consent-3-requires-channel"), HISTORY));
    }

    @Test
    void latestMeansTheLastSchemaInTheHistory() {
        Schema requiresChannel = candidate("consent-3-requires-channel");

        assertTrue(policy.allows(BACKWARD, requiresChannel, List.of(VERSION_1, VERSION_2)));
        assertFalse(policy.allows(BACKWARD, requiresChannel, List.of(VERSION_2, VERSION_1)));
    }

    @Test
    void rejectionNamesBothSchemas() {
        SchemaValidationException e = assertThrows(SchemaValidationException.class,
            () -> policy.validate(Policy.BACKWARD_TRANSITIVE, candidate("consent-3-requires-channel"), HISTORY));

        assertTrue(e.getMessage().startsWith("Unable to read schema:"));
        assertTrue(e.getMessage().contains("Policy history, version 1."));
    }
}
