package com.javanibble.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An entry in the bank's audit trail: who did what, when, and whether it worked.
 * <p>
 * This is an ordinary Java class that existed before anyone thought of Avro.
 * Avro's reflect data model reads its fields directly, so it needs no
 * annotations and no generated code. It does need a no-argument constructor,
 * because the reader creates an empty instance and then sets each field.
 */
public class AuditEvent {

    /** Shared by every instance, so reflection leaves it out of the schema. */
    public static final String SOURCE_SYSTEM = "online-banking";

    private String eventId;
    private long occurredAtEpochMillis;
    private String actorId;
    private AuditAction action;
    private boolean success;
    private List<String> tags = new ArrayList<>();

    /** Not part of the event's data, so reflection leaves it out of the schema. */
    private transient String cachedSummary;

    public AuditEvent() {
    }

    public AuditEvent(String eventId, long occurredAtEpochMillis, String actorId,
                      AuditAction action, boolean success, List<String> tags) {
        this.eventId = eventId;
        this.occurredAtEpochMillis = occurredAtEpochMillis;
        this.actorId = actorId;
        this.action = action;
        this.success = success;
        this.tags = new ArrayList<>(tags);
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

    public boolean isSuccess() {
        return success;
    }

    public List<String> getTags() {
        return tags;
    }

    public String summary() {
        if (cachedSummary == null) {
            cachedSummary = actorId + " " + action + (success ? " succeeded" : " failed");
        }
        return cachedSummary;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AuditEvent that
            && occurredAtEpochMillis == that.occurredAtEpochMillis
            && success == that.success
            && Objects.equals(eventId, that.eventId)
            && Objects.equals(actorId, that.actorId)
            && action == that.action
            && Objects.equals(tags, that.tags);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, occurredAtEpochMillis, actorId, action, success, tags);
    }

    @Override
    public String toString() {
        return "AuditEvent[" + eventId + ", " + summary() + "]";
    }
}
