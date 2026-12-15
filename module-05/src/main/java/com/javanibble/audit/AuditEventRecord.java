package com.javanibble.audit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.specific.SpecificRecordBase;

/**
 * The audit event as a specific record, for Section 5.4.
 * <p>
 * Module 4 let the {@code avro-maven-plugin} generate classes like this one.
 * This module has no code generation, so the class is written by hand, reduced
 * to what the specific data model needs:
 * <ul>
 *   <li>a public no-argument constructor;</li>
 *   <li>{@link #getSchema()}, returning a schema whose full name is this class's name,
 *       which is how the reader finds the class to create;</li>
 *   <li>{@link #get(int)} and {@link #put(int, Object)}, which read and set fields by position.</li>
 * </ul>
 * The schema comes from {@code audit-event.avsc}. Its string fields carry
 * {@code "avro.java.string": "String"}, so the reader hands {@code put} a
 * {@code String} rather than a {@code Utf8}. The enum's full name,
 * {@code com.javanibble.audit.AuditAction}, matches the Java enum, so the reader
 * creates {@link AuditAction} values.
 */
public class AuditEventRecord extends SpecificRecordBase {

    public static final Schema SCHEMA$ = loadSchema();

    private AuditAction action;
    private String actorId;
    private String eventId;
    private long occurredAtEpochMillis;
    private boolean success;
    private List<String> tags = new ArrayList<>();

    public AuditEventRecord() {
    }

    public AuditEventRecord(String eventId, long occurredAtEpochMillis, String actorId,
                            AuditAction action, boolean success, List<String> tags) {
        this.eventId = eventId;
        this.occurredAtEpochMillis = occurredAtEpochMillis;
        this.actorId = actorId;
        this.action = action;
        this.success = success;
        this.tags = new ArrayList<>(tags);
    }

    @Override
    public Schema getSchema() {
        return SCHEMA$;
    }

    @Override
    public Object get(int field) {
        return switch (field) {
            case 0 -> action;
            case 1 -> actorId;
            case 2 -> eventId;
            case 3 -> occurredAtEpochMillis;
            case 4 -> success;
            case 5 -> tags;
            default -> throw new AvroRuntimeException("Bad index " + field);
        };
    }

    @Override
    @SuppressWarnings("unchecked")
    public void put(int field, Object value) {
        switch (field) {
            case 0 -> action = (AuditAction) value;
            case 1 -> actorId = (String) value;
            case 2 -> eventId = (String) value;
            case 3 -> occurredAtEpochMillis = (Long) value;
            case 4 -> success = (Boolean) value;
            case 5 -> tags = (List<String>) value;
            default -> throw new AvroRuntimeException("Bad index " + field);
        }
    }

    public AuditAction getAction() {
        return action;
    }

    public String getActorId() {
        return actorId;
    }

    public String getEventId() {
        return eventId;
    }

    public long getOccurredAtEpochMillis() {
        return occurredAtEpochMillis;
    }

    public boolean isSuccess() {
        return success;
    }

    public List<String> getTags() {
        return tags;
    }

    private static Schema loadSchema() {
        try (InputStream in = AuditEventRecord.class.getResourceAsStream("/schemas/audit-event.avsc")) {
            return new SchemaParser().parse(in).mainSchema();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
