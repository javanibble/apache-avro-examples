package com.javanibble.module_06.section_04;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

import com.javanibble.module_06.support.AvroBinary;
import com.javanibble.module_06.support.Schemas;

import org.apache.avro.Conversions;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericFixed;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 6.4 – UUIDs and durations.
 * <p>
 * The same value can have two sizes. The {@code uuid} logical type can sit on
 * two base types:
 * <ul>
 *   <li>a {@code string}, holding the 36-character text form: 37 bytes with its length;</li>
 *   <li>a {@code fixed} of size 16, holding the raw 128 bits: 16 bytes.</li>
 * </ul>
 * {@link Conversions.UUIDConversion} handles both, so Java sees a {@link UUID}
 * either way. The string form is readable in a debugger; the fixed form is
 * less than half the size.
 * <p>
 * A {@code duration} is a {@code fixed} of size 12 holding three separate
 * unsigned 32-bit numbers, little-endian: months, days and milliseconds. They
 * are kept apart because they do not convert into each other: a month is 28
 * to 31 days, and a day is 23 to 25 hours when clocks change. Java has no single
 * type for that, so Avro has no built-in conversion, and {@link HoldPeriod}
 * reads and writes the three numbers itself.
 */
public final class TransactionIdentifiers {

    public static final String RESOURCE = "/schemas/transaction-identifiers.avsc";

    /**
     * An Avro duration: months, days and milliseconds, each between 0 and 4,294,967,295.
     */
    public record HoldPeriod(long months, long days, long millis) {

        private static final long MAX = 0xFFFF_FFFFL;

        public HoldPeriod {
            if (months < 0 || months > MAX || days < 0 || days > MAX || millis < 0 || millis > MAX) {
                throw new IllegalArgumentException("Each part of a duration must fit in an unsigned 32-bit number");
            }
        }

        byte[] toBytes() {
            return ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .putInt((int) months).putInt((int) days).putInt((int) millis)
                .array();
        }

        static HoldPeriod fromBytes(byte[] bytes) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            return new HoldPeriod(
                Integer.toUnsignedLong(buffer.getInt()),
                Integer.toUnsignedLong(buffer.getInt()),
                Integer.toUnsignedLong(buffer.getInt()));
        }
    }

    /** The values this schema holds, as they are read back. */
    public record Identifiers(UUID idAsString, UUID idAsFixed, HoldPeriod holdPeriod) {
    }

    private final Schema schema = Schemas.load(RESOURCE);
    private final GenericData model = new GenericData();

    public TransactionIdentifiers() {
        model.addLogicalTypeConversion(new Conversions.UUIDConversion());
    }

    public byte[] encode(UUID transactionId, HoldPeriod holdPeriod) {
        Schema durationSchema = schema.getField("holdPeriod").schema();
        GenericRecord record = new GenericData.Record(schema);
        record.put("idAsString", transactionId);
        record.put("idAsFixed", transactionId);
        record.put("holdPeriod", new GenericData.Fixed(durationSchema, holdPeriod.toBytes()));
        return AvroBinary.encode(schema, model, record);
    }

    public Identifiers decode(byte[] bytes) {
        GenericRecord record = AvroBinary.decode(schema, model, bytes);
        return new Identifiers(
            (UUID) record.get("idAsString"),
            (UUID) record.get("idAsFixed"),
            HoldPeriod.fromBytes(((GenericFixed) record.get("holdPeriod")).bytes()));
    }

    /** Encodes a value on its own, so its size can be compared. */
    public byte[] encodeField(String fieldName, Object value) {
        return AvroBinary.encode(schema.getField(fieldName).schema(), model, value);
    }

    public Schema schema() {
        return schema;
    }
}
