package com.javanibble.module_10.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.javanibble.tokens.TokenAction;
import com.javanibble.tokens.TokenEvent;
import com.javanibble.tokens.TokenType;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumWriter;

/**
 * Sample token events, plain binary encoding and the schemas in
 * {@code src/main/resources/schemas}.
 * <p>
 * {@link TokenEvent} is generated from {@code src/main/avro/token-event.avsc},
 * version 2 of the event.
 */
public final class TokenEvents {

    public static final Instant ISSUED_AT = Instant.parse("2026-12-15T09:30:00Z");

    private TokenEvents() {
    }

    /** An access token issued to the budgeting app for Alice. */
    public static TokenEvent issued(String eventId) {
        return TokenEvent.newBuilder()
            .setEventId(eventId)
            .setClientId("budget-app")
            .setSubject("alice@example.com")
            .setAction(TokenAction.ISSUED)
            .setTokenType(TokenType.ACCESS)
            .setScopes(List.of("accounts:read", "payments:write"))
            .setAccessToken("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJhbGljZSJ9.c2lnbmF0dXJl")
            .setIssuedAt(ISSUED_AT)
            .setExpiresAt(ISSUED_AT.plusSeconds(3_600))
            .setIpAddress("203.0.113.7")
            .setAttributes(Map.of("grant_type", "authorization_code"))
            .build();
    }

    /** Writes an event in plain Avro binary. */
    public static byte[] encode(TokenEvent event) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new SpecificDatumWriter<>(TokenEvent.class).write(event, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Parses one schema file from the classpath, such as {@code /schemas/token-event-v1.avsc}. */
    public static Schema load(String resource) {
        try (InputStream in = TokenEvents.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Schema not found on the classpath: " + resource);
            }
            return new SchemaParser().parse(in).mainSchema();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
    }
}
