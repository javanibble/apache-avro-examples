package com.javanibble.module_05.section_03;

import java.io.IOException;

import com.javanibble.audit.Actor;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.io.Decoder;
import org.apache.avro.io.Encoder;
import org.apache.avro.reflect.CustomEncoding;

/**
 * Module 5.3 – Java records and custom encodings.
 * <p>
 * Java records need help. Reflection reads an object by creating an empty
 * instance with a no-argument constructor and then setting each field. A
 * record has neither: its fields are final and only its canonical constructor
 * can set them. Reflection can derive a schema for {@link Actor} and even write
 * one, but reading fails with {@code NoSuchMethodException: Actor.<init>()}.
 * <p>
 * A {@link CustomEncoding} takes over for one type. It declares the schema it
 * writes in its constructor, then writes and reads the values itself, in
 * schema order, with the {@link Encoder} and {@link Decoder} calls from
 * Module 1.3. Reading collects the components first and calls the record's
 * constructor last. The field that holds an {@code Actor} opts in with
 * {@code @AvroEncode(using = ActorEncoding.class)}; see
 * {@link com.javanibble.audit.SessionEvent}.
 * <p>
 * The encoding also lets {@code ipAddress} be {@code null}, which plain
 * reflection would not allow, by writing it as a {@code ["null", "string"]} union.
 * Because the bytes follow the declared schema exactly, any Avro reader can
 * decode them, with or without this class.
 */
public class ActorEncoding extends CustomEncoding<Actor> {

    /** The schema this encoding writes. Field order here must match the order of the calls below. */
    public static final Schema ACTOR_SCHEMA = SchemaBuilder.record("Actor")
        .namespace("com.javanibble.audit")
        .fields()
            .requiredString("userId")
            .requiredString("role")
            .optionalString("ipAddress")
        .endRecord();

    public ActorEncoding() {
        schema = ACTOR_SCHEMA;
    }

    @Override
    protected void write(Object datum, Encoder out) throws IOException {
        Actor actor = (Actor) datum;
        out.writeString(actor.userId());
        out.writeString(actor.role());
        if (actor.ipAddress() == null) {
            out.writeIndex(0); // union branch "null"
            out.writeNull();
        } else {
            out.writeIndex(1); // union branch "string"
            out.writeString(actor.ipAddress());
        }
    }

    @Override
    protected Actor read(Object reuse, Decoder in) throws IOException {
        String userId = in.readString();
        String role = in.readString();
        String ipAddress = null;
        if (in.readIndex() == 1) {
            ipAddress = in.readString();
        } else {
            in.readNull();
        }
        return new Actor(userId, role, ipAddress);
    }
}
