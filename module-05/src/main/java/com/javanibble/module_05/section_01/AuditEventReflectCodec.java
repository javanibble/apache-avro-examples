package com.javanibble.module_05.section_01;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import com.javanibble.audit.AuditEvent;

import org.apache.avro.Schema;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.reflect.ReflectData;
import org.apache.avro.reflect.ReflectDatumReader;
import org.apache.avro.reflect.ReflectDatumWriter;

/**
 * Module 5.1 – schemas from Java classes.
 * <p>
 * The class can define the schema. {@link ReflectData} looks at the fields of
 * {@link AuditEvent} and derives a record schema from them:
 * <ul>
 *   <li>the record's name and namespace come from the class and its package;</li>
 *   <li>every non-static, non-transient field becomes a field, in <em>alphabetical</em>
 *       order, not the order they are declared in;</li>
 *   <li>Java types map to Avro types: {@code String} to {@code string}, {@code long}
 *       to {@code long}, an enum to an enum, a {@code List} to an array;</li>
 *   <li>every field is required. A {@code null} fails when writing.</li>
 * </ul>
 * Reading creates an empty object with the no-argument constructor, then sets
 * each field directly, even private ones. A class without such a constructor
 * can be written but not read.
 * <p>
 * For a {@code List} field, the schema records the Java type as
 * {@code "java-class": "java.util.List"}, and the reader loads that class. It is
 * not trusted by default, which is why this module's POM trusts it.
 */
public final class AuditEventReflectCodec {

    private final Schema schema;
    private final ReflectDatumWriter<AuditEvent> writer;
    private final ReflectDatumReader<AuditEvent> reader;

    public AuditEventReflectCodec() {
        this(ReflectData.get());
    }

    /**
     * Uses a data model of your own. Like {@code SpecificData} in Module 4.2, each
     * {@link ReflectData} caches the classes it has already looked up and trusted.
     */
    public AuditEventReflectCodec(ReflectData model) {
        this.schema = model.getSchema(AuditEvent.class);
        this.writer = new ReflectDatumWriter<>(schema, model);
        this.reader = new ReflectDatumReader<>(schema, schema, model);
    }

    public Schema schema() {
        return schema;
    }

    public byte[] encode(AuditEvent event) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            writer.write(event, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    public AuditEvent decode(byte[] bytes) {
        try {
            return reader.read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
