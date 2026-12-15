package com.javanibble.module_10.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 10.3 – schemas can carry your own metadata.
 */
class TokenEventMaskerTest {

    private final TokenEventMasker masker = new TokenEventMasker();
    private final TokenEvent issued = TokenEvents.issued("E-1");

    @Test
    void toStringPrintsTheCredential() {
        // The risk: logging the event logs a working bearer token.
        assertTrue(issued.toString().contains(issued.getAccessToken()));
    }

    @Test
    void schemaMarksTheSensitiveFields() {
        assertEquals(List.of("subject", "accessToken", "ipAddress"),
            TokenEventMasker.sensitiveFields(TokenEvent.getClassSchema()));
    }

    @Test
    void customPropertySurvivesCodeGenerationAsAJsonValue() {
        Object sensitive = TokenEvent.getClassSchema().getField("accessToken").getObjectProp("sensitive");

        assertEquals(Boolean.TRUE, sensitive);
    }

    @Test
    void logStringHidesEverySensitiveValue() {
        String logged = masker.toLogString(issued);

        assertFalse(logged.contains(issued.getAccessToken()));
        assertFalse(logged.contains("alice@example.com"));
        assertFalse(logged.contains("203.0.113.7"));
        assertTrue(logged.contains("\"accessToken\": \"****\""));
        assertTrue(logged.contains("\"clientId\": \"budget-app\""));
    }

    @Test
    void maskingLeavesTheEventUnchanged() {
        TokenEvent masked = masker.mask(issued);

        assertEquals("****", masked.getAccessToken());
        assertEquals("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJhbGljZSJ9.c2lnbmF0dXJl", issued.getAccessToken());
        assertEquals(issued.getScopes(), masked.getScopes());
    }

    @Test
    void missingOptionalValueStaysMissing() {
        TokenEvent withoutIp = TokenEvent.newBuilder(issued).setIpAddress(null).build();

        assertNull(masker.mask(withoutIp).getIpAddress());
    }

    @Test
    void stringValueIsNotTheSameAsTrue() {
        // "sensitive": "true" is a string, not the JSON boolean, and is not treated as sensitive.
        Schema quoted = SchemaParser.parseSingle("""
            {"type": "record", "name": "Quoted", "fields": [
              {"name": "token", "type": "string", "sensitive": "true"}]}
            """);

        assertEquals(List.of(), TokenEventMasker.sensitiveFields(quoted));
    }
}
