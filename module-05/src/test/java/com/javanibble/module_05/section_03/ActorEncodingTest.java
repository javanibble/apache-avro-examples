package com.javanibble.module_05.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HexFormat;

import com.javanibble.audit.Actor;
import com.javanibble.audit.SessionEvent;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.reflect.ReflectData;
import org.apache.avro.reflect.ReflectDatumReader;
import org.apache.avro.reflect.ReflectDatumWriter;
import org.junit.jupiter.api.Test;

/**
 * Module 5.3 – Java records need help.
 * <p>
 * The first three tests show what plain reflection does with the {@link Actor}
 * record. The rest use {@link SessionEvent}, whose {@code actor} field is
 * handled by {@link ActorEncoding}.
 */
class ActorEncodingTest {

    private final SessionEvent anonymousIp = new SessionEvent(
        "S-1", new Actor("u-1001", "CUSTOMER", null), 1_767_225_600_000L);

    @Test
    void reflectionDescribesARecordButMakesEveryComponentRequired() {
        Schema schema = ReflectData.get().getSchema(Actor.class);

        assertEquals(Schema.Type.STRING, schema.getField("ipAddress").schema().getType());
    }

    @Test
    void reflectionCannotWriteARecordWithANullComponent() {
        assertThrows(NullPointerException.class, () -> encode(Actor.class, new Actor("u-1001", "CUSTOMER", null)));
    }

    @Test
    void reflectionCannotReadARecord() throws IOException {
        byte[] bytes = encode(Actor.class, new Actor("u-1001", "CUSTOMER", "10.0.0.7"));

        RuntimeException e = assertThrows(RuntimeException.class, () -> decode(Actor.class, bytes));

        assertTrue(e.getMessage().endsWith("NoSuchMethodException: com.javanibble.audit.Actor.<init>()"), e.getMessage());
    }

    @Test
    void annotatedFieldUsesTheEncodingsSchema() {
        Schema actor = ReflectData.get().getSchema(SessionEvent.class).getField("actor").schema();

        assertEquals(ActorEncoding.ACTOR_SCHEMA, actor);
        assertEquals(Schema.Type.UNION, actor.getField("ipAddress").schema().getType());
    }

    @Test
    void recordRoundTripsThroughTheCustomEncoding() throws IOException {
        SessionEvent decoded = decode(SessionEvent.class, encode(SessionEvent.class, anonymousIp));

        assertEquals(anonymousIp, decoded);
    }

    @Test
    void nullComponentIsWrittenAsTheNullBranch() throws IOException {
        SessionEvent withIp = new SessionEvent(
            "S-2", new Actor("u-1001", "CUSTOMER", "10.0.0.7"), 1_767_225_600_000L);

        assertEquals(withIp, decode(SessionEvent.class, encode(SessionEvent.class, withIp)));
        assertEquals(null, decode(SessionEvent.class, encode(SessionEvent.class, anonymousIp)).getActor().ipAddress());
    }

    @Test
    void encodingWritesExactlyWhatItsSchemaDescribes() throws IOException {
        byte[] bytes = encode(SessionEvent.class, anonymousIp);

        // actor: "u-1001", "CUSTOMER", null branch | sessionId: "S-1" | startedAtEpochMillis
        assertEquals("0c752d31303031" + "10435553544f4d4552" + "00" + "06532d31" + "80a0d5edee66",
            HexFormat.of().formatHex(bytes));
    }

    @Test
    void anyReaderCanDecodeTheBytesWithoutTheEncoding() throws IOException {
        byte[] bytes = encode(SessionEvent.class, anonymousIp);
        Schema schema = ReflectData.get().getSchema(SessionEvent.class);

        GenericRecord generic = new GenericDatumReader<GenericRecord>(schema)
            .read(null, DecoderFactory.get().binaryDecoder(bytes, null));

        GenericRecord actor = (GenericRecord) generic.get("actor");
        assertEquals("CUSTOMER", actor.get("role").toString());
    }

    private static <T> byte[] encode(Class<T> type, T value) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new ReflectDatumWriter<>(type).write(value, encoder);
        encoder.flush();
        return out.toByteArray();
    }

    private static <T> T decode(Class<T> type, byte[] bytes) throws IOException {
        return new ReflectDatumReader<>(type).read(null, DecoderFactory.get().binaryDecoder(bytes, null));
    }
}
