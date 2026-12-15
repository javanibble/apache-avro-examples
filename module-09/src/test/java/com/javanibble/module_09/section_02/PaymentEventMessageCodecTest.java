package com.javanibble.module_09.section_02;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.HexFormat;

import com.javanibble.module_09.section_01.SchemaFingerprints;
import com.javanibble.module_09.support.PaymentEvents;
import com.javanibble.payments.PaymentEvent;

import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.message.BadHeaderException;
import org.apache.avro.message.MissingSchemaException;
import org.junit.jupiter.api.Test;

/**
 * Module 9.2 – ten bytes replace the schema.
 */
class PaymentEventMessageCodecTest {

    private final PaymentEventMessageCodec codec = new PaymentEventMessageCodec();
    private final PaymentEvent settled = PaymentEvents.settled("P-1");
    private final byte[] message = codec.encode(settled);

    @Test
    void messageStartsWithTheMarker() {
        assertArrayEquals(new byte[] {(byte) 0xC3, 0x01}, Arrays.copyOf(message, 2));
    }

    @Test
    void markerIsFollowedByTheFingerprint() {
        assertEquals(SchemaFingerprints.fingerprint64(PaymentEvent.getClassSchema()),
            PaymentEventMessageCodec.fingerprintOf(message));
        // Little-endian: the fingerprint 1c0675421c21a178 is written backwards.
        assertEquals("c301" + "78a1211c4275061c", HexFormat.of().formatHex(message, 0, 10));
    }

    @Test
    void headerAddsTenBytes() {
        byte[] plain = codec.plainBinary(settled);

        assertEquals(plain.length + 10, message.length);
        assertArrayEquals(plain, Arrays.copyOfRange(message, 10, message.length));
    }

    @Test
    void roundTripKeepsTheEvent() {
        assertEquals(settled, codec.decode(message));
        assertEquals(PaymentEvents.rejected("P-2", "Insufficient funds"),
            codec.decode(codec.encode(PaymentEvents.rejected("P-2", "Insufficient funds"))));
    }

    @Test
    void genericWriterProducesTheSameMessage() {
        GenericRecord generic = new GenericData.Record(PaymentEvent.getClassSchema());
        PaymentEvent.getClassSchema().getFields().forEach(field -> generic.put(field.name(), settled.get(field.name())));
        generic.put("type", new GenericData.EnumSymbol(PaymentEvent.getClassSchema().getField("type").schema(), "SETTLED"));
        generic.put("occurredAt", PaymentEvents.OCCURRED_AT.toEpochMilli());

        assertArrayEquals(message, codec.encode(generic));
    }

    @Test
    void otherBytesAreRejectedByTheMarker() {
        byte[] notAvro = message.clone();
        notAvro[0] = 0;

        BadHeaderException e = assertThrows(BadHeaderException.class, () -> codec.decode(notAvro));

        assertEquals("Unrecognized header bytes: 0x00 0x01", e.getMessage());
    }

    @Test
    void messageShorterThanTheHeaderIsRejected() {
        BadHeaderException e = assertThrows(BadHeaderException.class,
            () -> codec.decode(new byte[] {(byte) 0xC3, 0x01, 0x78}));

        assertEquals("Not enough header bytes", e.getMessage());
    }

    @Test
    void unknownFingerprintIsRejected() {
        byte[] otherSchema = codec.encode(PaymentEvents.initiatedV1("P-0"));

        MissingSchemaException e = assertThrows(MissingSchemaException.class, () -> codec.decode(otherSchema));

        assertEquals("Cannot resolve schema for fingerprint: "
            + SchemaFingerprints.fingerprint64(PaymentEvents.V1), e.getMessage());
    }
}
