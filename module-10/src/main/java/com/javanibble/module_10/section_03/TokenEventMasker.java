package com.javanibble.module_10.section_03;

import java.util.List;

import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;

/**
 * Module 10.3 – masking sensitive fields.
 * <p>
 * Schemas can carry your own metadata. Any attribute Avro doesn't know is
 * kept as a property, also in generated classes, so the token event schema marks
 * personal data and credentials with
 * <pre>{"name": "accessToken", "type": "string", "sensitive": true}</pre>
 * {@link Schema.Field#getObjectProp(String)} returns the JSON value, here
 * {@code Boolean.TRUE}.
 * <p>
 * This matters because a record's {@code toString()} prints every value as JSON:
 * logging an event would log a working bearer token. The masker copies the
 * event and replaces each sensitive string with {@link #MASK}. The schema, not
 * the masking code, decides what is sensitive, so a new sensitive field is
 * masked as soon as the schema marks it.
 */
public final class TokenEventMasker {

    public static final String MASK = "****";
    public static final String SENSITIVE = "sensitive";

    /** The names of the fields marked {@code "sensitive": true}. */
    public static List<String> sensitiveFields(Schema schema) {
        return schema.getFields().stream()
            .filter(field -> Boolean.TRUE.equals(field.getObjectProp(SENSITIVE)))
            .map(Schema.Field::name)
            .toList();
    }

    /** A copy of the event with every sensitive value masked. The event itself is unchanged. */
    public TokenEvent mask(TokenEvent event) {
        TokenEvent masked = TokenEvent.newBuilder(event).build();
        for (String name : sensitiveFields(event.getSchema())) {
            Schema.Field field = event.getSchema().getField(name);
            if (masked.get(field.pos()) instanceof CharSequence) {
                masked.put(field.pos(), MASK);
            }
        }
        return masked;
    }

    /** The event as JSON, safe to log. */
    public String toLogString(TokenEvent event) {
        return mask(event).toString();
    }
}
