package com.javanibble.module_05.section_02;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;

import com.javanibble.audit.AuditAction;

import org.apache.avro.Schema;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.reflect.AvroAlias;
import org.apache.avro.reflect.AvroDefault;
import org.apache.avro.reflect.AvroDoc;
import org.apache.avro.reflect.AvroIgnore;
import org.apache.avro.reflect.AvroMeta;
import org.apache.avro.reflect.AvroName;
import org.apache.avro.reflect.Nullable;
import org.apache.avro.reflect.ReflectData;
import org.apache.avro.reflect.ReflectDatumReader;
import org.apache.avro.reflect.ReflectDatumWriter;

/**
 * Module 5.2 – reflect annotations.
 * <p>
 * Annotations fill the gaps that plain reflection leaves. Each field of this
 * audit event uses one:
 * <table>
 *   <caption>Reflect annotations used in this class</caption>
 *   <tr><th>Annotation</th><th>Effect on the schema</th></tr>
 *   <tr><td>{@link AvroDoc}</td><td>Adds {@code doc} to the record or field.</td></tr>
 *   <tr><td>{@link AvroName}</td><td>Uses a different field name in the schema, here {@code occurred_at}.</td></tr>
 *   <tr><td>{@link Nullable}</td><td>Makes the type {@code ["null", ...]}, so the field may be {@code null}.</td></tr>
 *   <tr><td>{@link AvroDefault}</td><td>Adds a default, written as JSON: {@code "\"web\""} for the string {@code web}.</td></tr>
 *   <tr><td>{@link AvroMeta}</td><td>Adds a custom property, here {@code "sensitive": "true"}, which Module 10.3 uses.</td></tr>
 *   <tr><td>{@link AvroAlias}</td><td>Records an old name for the field, which Module 7.3 uses.</td></tr>
 *   <tr><td>{@link AvroIgnore}</td><td>Leaves the field out of the schema altogether.</td></tr>
 * </table>
 * Like any reflected field, a field without {@code @Nullable} must never be
 * {@code null}. {@code @AvroDefault} does not change that: as in Module 3.2, a
 * default is not used when writing.
 */
@AvroDoc("An audit event whose schema is shaped by reflect annotations.")
public class AnnotatedAuditEvent {

    @AvroDoc("Unique identifier of the event.")
    private String eventId;

    @AvroName("occurred_at")
    private long occurredAtEpochMillis;

    @AvroAlias(alias = "userId")
    private String actorId;

    private AuditAction action;

    @Nullable
    @AvroDoc("Why the action failed. Null when it succeeded.")
    private String failureReason;

    @AvroDefault("\"web\"")
    private String channel;

    @Nullable
    @AvroMeta(key = "sensitive", value = "true")
    private String ipAddress;

    @AvroIgnore
    private String sessionToken;

    public AnnotatedAuditEvent() {
    }

    public AnnotatedAuditEvent(String eventId, long occurredAtEpochMillis, String actorId, AuditAction action,
                               String failureReason, String channel, String ipAddress, String sessionToken) {
        this.eventId = eventId;
        this.occurredAtEpochMillis = occurredAtEpochMillis;
        this.actorId = actorId;
        this.action = action;
        this.failureReason = failureReason;
        this.channel = channel;
        this.ipAddress = ipAddress;
        this.sessionToken = sessionToken;
    }

    /** The schema derived from this class and its annotations. */
    public static Schema schema() {
        return ReflectData.get().getSchema(AnnotatedAuditEvent.class);
    }

    public static byte[] encode(AnnotatedAuditEvent event) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new ReflectDatumWriter<>(AnnotatedAuditEvent.class).write(event, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    public static AnnotatedAuditEvent decode(byte[] bytes) {
        try {
            return new ReflectDatumReader<>(AnnotatedAuditEvent.class).read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String getEventId() {
        return eventId;
    }

    public long getOccurredAtEpochMillis() {
        return occurredAtEpochMillis;
    }

    public String getActorId() {
        return actorId;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getChannel() {
        return channel;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getSessionToken() {
        return sessionToken;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AnnotatedAuditEvent that
            && occurredAtEpochMillis == that.occurredAtEpochMillis
            && Objects.equals(eventId, that.eventId)
            && Objects.equals(actorId, that.actorId)
            && action == that.action
            && Objects.equals(failureReason, that.failureReason)
            && Objects.equals(channel, that.channel)
            && Objects.equals(ipAddress, that.ipAddress)
            && Objects.equals(sessionToken, that.sessionToken);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, occurredAtEpochMillis, actorId, action, failureReason, channel, ipAddress, sessionToken);
    }
}
