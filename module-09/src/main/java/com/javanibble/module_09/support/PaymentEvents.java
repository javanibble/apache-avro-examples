package com.javanibble.module_09.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;

import com.javanibble.payments.PaymentEvent;
import com.javanibble.payments.PaymentEventType;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Sample payment events and the schemas in {@code src/main/resources/schemas}.
 * <p>
 * {@link PaymentEvent} is generated from {@code src/main/avro/payment-event.avsc},
 * version 2 of the event. {@code payment-event-v1.avsc} is the version before it,
 * which older producers still write.
 */
public final class PaymentEvents {

    public static final Schema V1 = load("/schemas/payment-event-v1.avsc");
    public static final Instant OCCURRED_AT = Instant.parse("2026-12-15T09:30:00Z");

    private PaymentEvents() {
    }

    /** A settled payment of 1,250.00 EUR. */
    public static PaymentEvent settled(String paymentId) {
        return PaymentEvent.newBuilder()
            .setEventId("E-" + paymentId)
            .setPaymentId(paymentId)
            .setType(PaymentEventType.SETTLED)
            .setAmountInCents(125_000)
            .setCurrency("EUR")
            .setOccurredAt(OCCURRED_AT)
            .setReason(null)
            .build();
    }

    /** A rejected payment, with the reason that version 2 added. */
    public static PaymentEvent rejected(String paymentId, String reason) {
        return PaymentEvent.newBuilder(settled(paymentId)).setType(PaymentEventType.REJECTED).setReason(reason).build();
    }

    /** An event as an older, version 1 producer creates it. */
    public static GenericRecord initiatedV1(String paymentId) {
        GenericRecord event = new GenericData.Record(V1);
        event.put("eventId", "E-" + paymentId);
        event.put("paymentId", paymentId);
        event.put("type", new GenericData.EnumSymbol(V1.getField("type").schema(), "INITIATED"));
        event.put("amountInCents", 500L);
        event.put("currency", "EUR");
        event.put("occurredAt", OCCURRED_AT.toEpochMilli());
        return event;
    }

    /** Parses one schema file from the classpath, such as {@code /schemas/payment-event-v1.avsc}. */
    public static Schema load(String resource) {
        try (InputStream in = PaymentEvents.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Schema not found on the classpath: " + resource);
            }
            return new SchemaParser().parse(in).mainSchema();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
    }
}
