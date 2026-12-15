package com.javanibble.module_06.section_03;

import java.time.Instant;
import java.time.LocalDateTime;

import com.javanibble.module_06.support.AvroBinary;
import com.javanibble.module_06.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.data.TimeConversions;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 6.3 – timestamps.
 * <p>
 * An instant is not a local time. Avro has two families of timestamps, each
 * stored as a {@code long} count since 1970-01-01T00:00:
 * <table>
 *   <caption>Timestamp logical types</caption>
 *   <tr><th>Logical type</th><th>Java type</th><th>Meaning</th></tr>
 *   <tr><td>{@code timestamp-millis}, {@code -micros}, {@code -nanos}</td><td>{@link Instant}</td>
 *       <td>One moment in time, the same everywhere. Counted from 1970 in UTC.</td></tr>
 *   <tr><td>{@code local-timestamp-millis}, {@code -micros}, {@code -nanos}</td><td>{@link LocalDateTime}</td>
 *       <td>A date and wall-clock time with no time zone, such as a branch's opening time.</td></tr>
 * </table>
 * The suffix sets the unit. A millisecond timestamp drops everything finer than
 * a millisecond, without warning. Choose the unit your data actually has.
 * <p>
 * {@link Booking} groups the four values this schema holds.
 */
public final class BookingTimestamps {

    public static final String RESOURCE = "/schemas/booking.avsc";

    /** The four timestamps of a booking, as they are read back. */
    public record Booking(Instant bookedAtMillis, Instant bookedAtMicros, Instant bookedAtNanos,
                          LocalDateTime branchLocalTime) {
    }

    private final Schema schema = Schemas.load(RESOURCE);
    private final GenericData model = new GenericData();

    public BookingTimestamps() {
        model.addLogicalTypeConversion(new TimeConversions.TimestampMillisConversion());
        model.addLogicalTypeConversion(new TimeConversions.TimestampMicrosConversion());
        model.addLogicalTypeConversion(new TimeConversions.TimestampNanosConversion());
        model.addLogicalTypeConversion(new TimeConversions.LocalTimestampMillisConversion());
    }

    /** Writes one instant at all three precisions, plus a local time. */
    public byte[] encode(Instant bookedAt, LocalDateTime branchLocalTime) {
        GenericRecord record = new GenericData.Record(schema);
        record.put("bookedAtMillis", bookedAt);
        record.put("bookedAtMicros", bookedAt);
        record.put("bookedAtNanos", bookedAt);
        record.put("branchLocalTime", branchLocalTime);
        return AvroBinary.encode(schema, model, record);
    }

    public Booking decode(byte[] bytes) {
        GenericRecord record = AvroBinary.decode(schema, model, bytes);
        return new Booking(
            (Instant) record.get("bookedAtMillis"),
            (Instant) record.get("bookedAtMicros"),
            (Instant) record.get("bookedAtNanos"),
            (LocalDateTime) record.get("branchLocalTime"));
    }

    /** Reads the raw {@code long} of one field, without conversions. */
    public long decodeRaw(byte[] bytes, String fieldName) {
        GenericRecord record = AvroBinary.decode(schema, GenericData.get(), bytes);
        return (Long) record.get(fieldName);
    }
}
