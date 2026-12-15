package com.javanibble.module_05.section_04;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import com.javanibble.audit.AuditEvent;
import com.javanibble.audit.AuditEventRecord;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DatumReader;
import org.apache.avro.io.DatumWriter;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.reflect.ReflectData;
import org.apache.avro.reflect.ReflectDatumReader;
import org.apache.avro.reflect.ReflectDatumWriter;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;

/**
 * Module 5.4 – choosing a data model.
 * <p>
 * Three models, one format. The same audit event can be held three ways:
 * <table>
 *   <caption>Avro's three data models</caption>
 *   <tr><th>Model</th><th>Java type</th><th>Schema comes from</th><th>Choose it for</th></tr>
 *   <tr><td>Generic</td><td>{@link GenericRecord}</td><td>A schema at runtime</td>
 *       <td>Schemas you do not know at compile time: tools, routers, schema registries</td></tr>
 *   <tr><td>Specific</td><td>{@link AuditEventRecord}</td><td>A schema compiled into the class</td>
 *       <td>Shared contracts between services, where the schema is the source of truth</td></tr>
 *   <tr><td>Reflect</td><td>{@link AuditEvent}</td><td>The Java class itself</td>
 *       <td>Existing classes you cannot or will not change</td></tr>
 * </table>
 * For the same schema all three write identical bytes, so a writer in one model
 * and a reader in another work together. Here the record names differ
 * ({@code AuditEvent} and {@code AuditEventRecord}), but names are never
 * written, so the bytes are still the same.
 */
public final class AuditEventModels {

    private final Schema fileSchema = AuditEventRecord.SCHEMA$;
    private final Schema reflectSchema = ReflectData.get().getSchema(AuditEvent.class);

    public byte[] writeGeneric(GenericRecord event) {
        return write(new GenericDatumWriter<>(fileSchema), event);
    }

    public byte[] writeSpecific(AuditEventRecord event) {
        return write(new SpecificDatumWriter<>(AuditEventRecord.class), event);
    }

    public byte[] writeReflect(AuditEvent event) {
        return write(new ReflectDatumWriter<>(AuditEvent.class), event);
    }

    public GenericRecord readGeneric(byte[] bytes) {
        return read(new GenericDatumReader<>(fileSchema), bytes);
    }

    public AuditEventRecord readSpecific(byte[] bytes) {
        return read(new SpecificDatumReader<>(AuditEventRecord.class), bytes);
    }

    public AuditEvent readReflect(byte[] bytes) {
        return read(new ReflectDatumReader<>(AuditEvent.class), bytes);
    }

    /** Builds the generic version of an event: a record filled in by field name. */
    public GenericRecord toGeneric(AuditEvent event) {
        GenericRecord record = new GenericData.Record(fileSchema);
        record.put("eventId", event.getEventId());
        record.put("occurredAtEpochMillis", event.getOccurredAtEpochMillis());
        record.put("actorId", event.getActorId());
        record.put("action", new GenericData.EnumSymbol(fileSchema.getField("action").schema(), event.getAction().name()));
        record.put("success", event.isSuccess());
        record.put("tags", event.getTags());
        return record;
    }

    /** Builds the specific version of an event. */
    public AuditEventRecord toSpecific(AuditEvent event) {
        return new AuditEventRecord(event.getEventId(), event.getOccurredAtEpochMillis(), event.getActorId(),
            event.getAction(), event.isSuccess(), event.getTags());
    }

    public Schema fileSchema() {
        return fileSchema;
    }

    public Schema reflectSchema() {
        return reflectSchema;
    }

    private static <T> byte[] write(DatumWriter<T> writer, T datum) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            writer.write(datum, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static <T> T read(DatumReader<T> reader, byte[] bytes) {
        try {
            return reader.read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
