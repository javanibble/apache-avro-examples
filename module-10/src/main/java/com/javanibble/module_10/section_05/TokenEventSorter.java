package com.javanibble.module_10.section_05;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryData;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Module 10.5 – sort order.
 * <p>
 * Avro can compare encoded data. {@link BinaryData#compare(byte[], int, byte[], int, Schema)}
 * walks two encoded records side by side and stops at the first difference,
 * without creating any objects. Sorting and merging tools, such as Hadoop's
 * shuffle, sort Avro data this way.
 * <p>
 * The schema defines the order. Records compare field by field, in schema
 * order, and each field's {@code order} attribute says how:
 * {@code ascending} (the default), {@code descending} or {@code ignore}. The
 * audit key in {@code token-audit-key.avsc} sorts by client, then newest first,
 * and ignores the event ID.
 * <p>
 * Two consequences are easy to miss:
 * <ul>
 *   <li>{@code equals} and {@code hashCode} of generic and specific records use
 *       the same rules, so fields marked {@code ignore} don't count there either;</li>
 *   <li>maps have no order, so comparing two records fails if it reaches a map
 *       field. {@code equals} still works.</li>
 * </ul>
 */
public final class TokenEventSorter {

    public static final Schema KEY = TokenEvents.load("/schemas/token-audit-key.avsc");

    /** Creates an audit key. */
    public GenericRecord key(String clientId, Instant issuedAt, String eventId) {
        GenericRecord key = new GenericData.Record(KEY);
        key.put("clientId", clientId);
        key.put("issuedAt", issuedAt.toEpochMilli());
        key.put("eventId", eventId);
        return key;
    }

    /** The audit key of a token event. */
    public GenericRecord keyOf(TokenEvent event) {
        return key(event.getClientId(), event.getIssuedAt(), event.getEventId());
    }

    /** Writes a key in plain binary. */
    public byte[] encode(GenericRecord key) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new GenericDatumWriter<GenericRecord>(KEY).write(key, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Reads a key back. */
    public GenericRecord decode(byte[] encoded) {
        try {
            return new GenericDatumReader<GenericRecord>(KEY).read(null, DecoderFactory.get().binaryDecoder(encoded, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Compares two encoded keys without decoding them. */
    public static int compare(byte[] first, byte[] second) {
        return BinaryData.compare(first, 0, second, 0, KEY);
    }

    /** Sorts encoded keys by the schema's order. */
    public List<byte[]> sort(List<byte[]> encodedKeys) {
        List<byte[]> sorted = new ArrayList<>(encodedKeys);
        sorted.sort(TokenEventSorter::compare);
        return sorted;
    }
}
