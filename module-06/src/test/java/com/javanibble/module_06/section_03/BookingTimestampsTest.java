package com.javanibble.module_06.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import com.javanibble.module_06.section_03.BookingTimestamps.Booking;

import org.junit.jupiter.api.Test;

/**
 * Module 6.3 – an instant is not a local time.
 */
class BookingTimestampsTest {

    private final BookingTimestamps timestamps = new BookingTimestamps();

    private final Instant bookedAt = Instant.parse("2026-12-15T09:30:00.123456789Z");
    private final LocalDateTime branchTime = LocalDateTime.of(2026, 12, 15, 10, 30, 0, 123_456_789);

    @Test
    void eachUnitKeepsOnlyItsOwnPrecision() {
        Booking booking = timestamps.decode(timestamps.encode(bookedAt, branchTime));

        assertEquals(Instant.parse("2026-12-15T09:30:00.123Z"), booking.bookedAtMillis());
        assertEquals(Instant.parse("2026-12-15T09:30:00.123456Z"), booking.bookedAtMicros());
        assertEquals(bookedAt, booking.bookedAtNanos());
    }

    @Test
    void localTimestampHasNoTimeZone() {
        Booking booking = timestamps.decode(timestamps.encode(bookedAt, branchTime));

        assertEquals(LocalDateTime.of(2026, 12, 15, 10, 30, 0, 123_000_000), booking.branchLocalTime());
    }

    @Test
    void instantIsStoredAsMillisecondsSince1970InUtc() {
        long raw = timestamps.decodeRaw(timestamps.encode(bookedAt, branchTime), "bookedAtMillis");

        assertEquals(bookedAt.toEpochMilli(), raw);
        assertEquals(1_797_327_000_123L, raw);
    }

    @Test
    void localTimeIsStoredAsIfItWereUtc() {
        long raw = timestamps.decodeRaw(timestamps.encode(bookedAt, branchTime.withNano(0)), "branchLocalTime");

        // 10:30 at the branch is stored as the count for 10:30 UTC, one hour more than the 09:30 UTC instant.
        assertEquals(1_797_330_600_000L, raw);
    }

    @Test
    void sameMomentInDifferentZonesIsOneInstant() {
        Instant amsterdam = ZonedDateTime.of(2026, 12, 15, 10, 30, 0, 0, ZoneId.of("Europe/Amsterdam")).toInstant();
        Instant newYork = ZonedDateTime.of(2026, 12, 15, 4, 30, 0, 0, ZoneId.of("America/New_York")).toInstant();

        Booking fromAmsterdam = timestamps.decode(timestamps.encode(amsterdam, branchTime));
        Booking fromNewYork = timestamps.decode(timestamps.encode(newYork, branchTime));

        assertEquals(fromAmsterdam.bookedAtMillis(), fromNewYork.bookedAtMillis());
    }

    @Test
    void nanosecondTimestampsEndIn2262() {
        // A long holds about 292 years of nanoseconds, counted from 1970.
        Instant tooLate = Instant.parse("2300-01-01T00:00:00Z");

        assertThrows(ArithmeticException.class, () -> timestamps.encode(tooLate, branchTime));
    }
}
