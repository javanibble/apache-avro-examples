package com.javanibble.audit;

import java.util.Objects;

import com.javanibble.module_05.section_03.ActorEncoding;

import org.apache.avro.reflect.AvroEncode;

/**
 * A user's session starting, for Section 5.3.
 * <p>
 * Its {@code actor} is a Java record, which reflection cannot create, so the
 * field is annotated with {@link AvroEncode} to hand its reading and writing to
 * {@link ActorEncoding}. The other fields are handled by reflection as usual.
 */
public class SessionEvent {

    private String sessionId;

    @AvroEncode(using = ActorEncoding.class)
    private Actor actor;

    private long startedAtEpochMillis;

    public SessionEvent() {
    }

    public SessionEvent(String sessionId, Actor actor, long startedAtEpochMillis) {
        this.sessionId = sessionId;
        this.actor = actor;
        this.startedAtEpochMillis = startedAtEpochMillis;
    }

    public String getSessionId() {
        return sessionId;
    }

    public Actor getActor() {
        return actor;
    }

    public long getStartedAtEpochMillis() {
        return startedAtEpochMillis;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SessionEvent that
            && startedAtEpochMillis == that.startedAtEpochMillis
            && Objects.equals(sessionId, that.sessionId)
            && Objects.equals(actor, that.actor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sessionId, actor, startedAtEpochMillis);
    }

    @Override
    public String toString() {
        return "SessionEvent[" + sessionId + ", " + actor + ", " + startedAtEpochMillis + "]";
    }
}
