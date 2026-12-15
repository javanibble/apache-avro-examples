package com.javanibble.module_09.section_02;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.javanibble.payments.PaymentEvent;

import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.message.BinaryMessageDecoder;
import org.apache.avro.message.BinaryMessageEncoder;
import org.apache.avro.specific.SpecificDatumWriter;

/**
 * Module 9.2 – single-object encoding.
 * <p>
 * Ten bytes replace the schema. A container file (Module 8) carries its
 * schema once, in the header, but a message on a queue stands alone. Avro's
 * single-object encoding starts every message with
 * <pre>
 * C3 01 | 8-byte CRC-64-AVRO fingerprint, little-endian | plain Avro binary
 * </pre>
 * The two marker bytes say "this is single-object Avro", and the fingerprint
 * (Section 9.1) names the writer's schema. A reader that knows the schema by
 * its fingerprint can then decode the rest.
 * <p>
 * Generated classes do this in {@code toByteBuffer()} and {@code fromByteBuffer()},
 * through {@link BinaryMessageEncoder} and {@link BinaryMessageDecoder}. For
 * generic records, create the encoder with a schema.
 */
public final class PaymentEventMessageCodec {

    /** The two bytes that start every single-object message. */
    public static final byte[] MARKER = {(byte) 0xC3, 0x01};

    /** The marker and the fingerprint. */
    public static final int HEADER_LENGTH = 10;

    /** Writes an event as a single-object message. */
    public byte[] encode(PaymentEvent event) {
        try {
            return bytes(PaymentEvent.getEncoder().encode(event));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Writes any record as a single-object message, with the record's own schema. */
    public byte[] encode(GenericRecord record) {
        try {
            return bytes(new BinaryMessageEncoder<GenericRecord>(GenericData.get(), record.getSchema()).encode(record));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads a message written with the current {@code PaymentEvent} schema. Section 9.3 reads older versions too. */
    public PaymentEvent decode(byte[] message) {
        try {
            return PaymentEvent.getDecoder().decode(message);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The fingerprint in a message's header. */
    public static long fingerprintOf(byte[] message) {
        return ByteBuffer.wrap(message, MARKER.length, Long.BYTES).order(ByteOrder.LITTLE_ENDIAN).getLong();
    }

    /** The event in plain Avro binary, without the header, for comparison. */
    public byte[] plainBinary(PaymentEvent event) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new SpecificDatumWriter<>(PaymentEvent.class).write(event, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static byte[] bytes(ByteBuffer buffer) {
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }
}
