package com.javanibble.module_05.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.javanibble.audit.AuditAction;
import com.javanibble.audit.AuditEvent;

import org.apache.avro.Schema;
import org.apache.avro.Schema.Field;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.reflect.ReflectData;
import org.apache.avro.reflect.ReflectDatumReader;
import org.apache.avro.reflect.ReflectDatumWriter;
import org.apache.avro.util.ClassSecurityValidator;
import org.junit.jupiter.api.Test;

/**
 * Module 5.1 – the class can define the schema.
 */
class AuditEventReflectCodecTest {

    private final AuditEventReflectCodec codec = new AuditEventReflectCodec();

    private final AuditEvent login = new AuditEvent(
        "E-1", 1_767_225_600_000L, "u-1001", AuditAction.LOGIN, true, List.of("mobile", "mfa"));

    @Test
    void nameAndNamespaceComeFromTheClass() {
        assertEquals("com.javanibble.audit.AuditEvent", codec.schema().getFullName());
    }

    @Test
    void fieldsAreInAlphabeticalOrderNotDeclarationOrder() {
        // AuditEvent declares eventId, occurredAtEpochMillis, actorId, action, success, tags.
        assertEquals(
            List.of("action", "actorId", "eventId", "occurredAtEpochMillis", "success", "tags"),
            codec.schema().getFields().stream().map(Field::name).toList());
    }

    @Test
    void staticAndTransientFieldsAreLeftOut() {
        assertNull(codec.schema().getField("SOURCE_SYSTEM"));
        assertNull(codec.schema().getField("cachedSummary"));
    }

    @Test
    void javaTypesMapToAvroTypes() {
        Schema schema = codec.schema();

        assertEquals(Schema.Type.ENUM, schema.getField("action").schema().getType());
        assertEquals(List.of("LOGIN", "LOGOUT", "VIEW_ACCOUNT", "CHANGE_LIMIT"),
            schema.getField("action").schema().getEnumSymbols());
        assertEquals(Schema.Type.STRING, schema.getField("eventId").schema().getType());
        assertEquals(Schema.Type.LONG, schema.getField("occurredAtEpochMillis").schema().getType());
        assertEquals(Schema.Type.BOOLEAN, schema.getField("success").schema().getType());
        assertEquals(Schema.Type.ARRAY, schema.getField("tags").schema().getType());
    }

    @Test
    void everyFieldIsRequired() {
        assertTrue(codec.schema().getFields().stream()
            .noneMatch(field -> field.schema().getType() == Schema.Type.UNION));
    }

    @Test
    void roundTripGivesAnEqualObject() {
        AuditEvent decoded = codec.decode(codec.encode(login));

        assertEquals(login, decoded);
        assertInstanceOf(String.class, decoded.getEventId(), "reflect reads strings as String, not Utf8");
    }

    @Test
    void transientFieldIsNotWrittenSoItStartsEmptyAfterReading() {
        login.summary(); // fills the cache

        AuditEvent decoded = codec.decode(codec.encode(login));

        assertEquals("u-1001 LOGIN succeeded", decoded.summary());
        assertEquals(32, codec.encode(login).length);
    }

    @Test
    void nullInAReflectedFieldFailsWhenWriting() {
        AuditEvent noActor = new AuditEvent("E-2", 1L, null, AuditAction.LOGOUT, true, List.of());

        NullPointerException e = assertThrows(NullPointerException.class, () -> codec.encode(noActor));

        assertEquals("null in com.javanibble.audit.AuditEvent", e.getMessage());
    }

    @Test
    void allowNullMakesEveryObjectFieldOptional() {
        Schema lenient = ReflectData.AllowNull.get().getSchema(AuditEvent.class);

        assertEquals(Schema.Type.UNION, lenient.getField("actorId").schema().getType());
        assertEquals(Schema.Type.LONG, lenient.getField("occurredAtEpochMillis").schema().getType(),
            "a primitive long can never be null");
    }

    @Test
    void listFieldRecordsItsJavaTypeInTheSchema() {
        Schema tags = codec.schema().getField("tags").schema();

        assertEquals("java.util.List", tags.getProp("java-class"));
    }

    @Test
    void thatJavaTypeIsNotTrustedByDefault() {
        // Without this module's POM setting, the reader would throw SecurityException for java.util.List.
        assertFalse(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES.isTrusted(List.class));
        assertEquals("java.util.List", System.getProperty("org.apache.avro.SERIALIZABLE_CLASSES"));
    }

    /** No no-argument constructor, so reflection can describe and write it, but not create it. */
    static class ImmutableAuditEvent {
        @SuppressWarnings("unused") // read by reflection, not by Java code
        private final String eventId;

        ImmutableAuditEvent(String eventId) {
            this.eventId = eventId;
        }
    }

    @Test
    void classWithoutANoArgumentConstructorCannotBeRead() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new ReflectDatumWriter<>(ImmutableAuditEvent.class).write(new ImmutableAuditEvent("E-3"), encoder);
        encoder.flush();
        ReflectDatumReader<ImmutableAuditEvent> reader = new ReflectDatumReader<>(ImmutableAuditEvent.class);

        RuntimeException e = assertThrows(RuntimeException.class,
            () -> reader.read(null, DecoderFactory.get().binaryDecoder(out.toByteArray(), null)));

        assertTrue(e.getMessage().contains("NoSuchMethodException"), e.getMessage());
        assertTrue(e.getMessage().endsWith("ImmutableAuditEvent.<init>()"), e.getMessage());
    }

    @Test
    void readerSetsPrivateFieldsDirectly() {
        AuditEvent decoded = codec.decode(codec.encode(
            new AuditEvent("E-4", 5L, "u-7", AuditAction.VIEW_ACCOUNT, false, new ArrayList<>(List.of("branch")))));

        // AuditEvent has no setters; the values still arrive.
        assertEquals("u-7", decoded.getActorId());
        assertEquals(List.of("branch"), decoded.getTags());
    }
}
