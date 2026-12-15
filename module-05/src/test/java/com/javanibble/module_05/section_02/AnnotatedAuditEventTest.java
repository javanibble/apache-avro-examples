package com.javanibble.module_05.section_02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;

import com.javanibble.audit.AuditAction;

import org.apache.avro.JsonProperties;
import org.apache.avro.Schema;
import org.apache.avro.Schema.Field;
import org.junit.jupiter.api.Test;

/**
 * Module 5.2 – annotations fill the gaps.
 * <p>
 * Each test looks at one annotation and what it does to the derived schema.
 */
class AnnotatedAuditEventTest {

    private final Schema schema = AnnotatedAuditEvent.schema();

    private final AnnotatedAuditEvent limitChange = new AnnotatedAuditEvent(
        "E-1", 1_767_225_600_000L, "u-1001", AuditAction.CHANGE_LIMIT,
        null, "mobile", "10.0.0.7", "session-secret");

    @Test
    void avroDocAddsDocumentation() {
        assertEquals("An audit event whose schema is shaped by reflect annotations.", schema.getDoc());
        assertEquals("Unique identifier of the event.", schema.getField("eventId").doc());
    }

    @Test
    void avroNameRenamesTheField() {
        assertNull(schema.getField("occurredAtEpochMillis"));
        assertEquals(Schema.Type.LONG, schema.getField("occurred_at").schema().getType());
    }

    @Test
    void nullableMakesTheFieldOptional() {
        Field failureReason = schema.getField("failureReason");

        assertEquals(List.of(Schema.Type.NULL, Schema.Type.STRING),
            failureReason.schema().getTypes().stream().map(Schema::getType).toList());
        assertEquals(JsonProperties.NULL_VALUE, failureReason.defaultVal());
    }

    @Test
    void avroDefaultAddsADefault() {
        assertEquals("web", schema.getField("channel").defaultVal());
    }

    @Test
    void avroMetaAddsACustomProperty() {
        // The value is always a string, "true", not the JSON boolean true.
        assertEquals("true", schema.getField("ipAddress").getProp("sensitive"));
    }

    @Test
    void avroAliasRecordsAnOldName() {
        assertEquals(Set.of("userId"), schema.getField("actorId").aliases());
    }

    @Test
    void avroIgnoreLeavesTheFieldOut() {
        assertNull(schema.getField("sessionToken"));
        assertEquals(
            List.of("action", "actorId", "channel", "eventId", "failureReason", "ipAddress", "occurred_at"),
            schema.getFields().stream().map(Field::name).toList());
    }

    @Test
    void annotatedClassRoundTripsAndDropsTheIgnoredField() {
        AnnotatedAuditEvent decoded = AnnotatedAuditEvent.decode(AnnotatedAuditEvent.encode(limitChange));

        assertEquals("u-1001", decoded.getActorId());
        assertEquals(1_767_225_600_000L, decoded.getOccurredAtEpochMillis());
        assertNull(decoded.getFailureReason());
        assertNull(decoded.getSessionToken(), "never written, so never read");
    }

    @Test
    void nullableFieldMayBeNullWhenWriting() {
        AnnotatedAuditEvent failed = new AnnotatedAuditEvent(
            "E-2", 1L, "u-1001", AuditAction.LOGIN, "WRONG_PASSWORD", "web", null, null);

        assertEquals(failed.getFailureReason(),
            AnnotatedAuditEvent.decode(AnnotatedAuditEvent.encode(failed)).getFailureReason());
    }

    @Test
    void defaultDoesNotAllowNullWhenWriting() {
        AnnotatedAuditEvent noChannel = new AnnotatedAuditEvent(
            "E-3", 1L, "u-1001", AuditAction.LOGIN, null, null, null, null);

        // channel has a default of "web", but as in Module 3.2 the writer does not use it.
        assertThrows(NullPointerException.class, () -> AnnotatedAuditEvent.encode(noChannel));
    }

    @Test
    void typeFromAnotherPackageKeepsItsOwnNamespace() {
        assertEquals("com.javanibble.module_05.section_02.AnnotatedAuditEvent", schema.getFullName());
        assertEquals("com.javanibble.audit.AuditAction", schema.getField("action").schema().getFullName());
    }
}
