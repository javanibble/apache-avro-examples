package com.javanibble.module_04.section_02;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;

import com.javanibble.module_04.section_01.PaymentFactory;
import com.javanibble.payments.initiation.Currency;
import com.javanibble.payments.initiation.PaymentInitiation;

import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificData;
import org.apache.avro.util.ClassSecurityValidator;
import org.apache.avro.util.ClassSecurityValidator.ClassSecurityPredicate;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 4.2 – generated classes must be trusted.
 */
class PaymentSpecificCodecTest {

    private final PaymentSpecificCodec codec = new PaymentSpecificCodec();

    private final PaymentInitiation payment = PaymentFactory.newPayment(
        "INS-1", "NL91ABNA0417164300", "Acme BV", "DE89370400440532013000",
        12_500L, Currency.EUR, LocalDate.of(2026, 12, 15));

    @Test
    void roundTripGivesAnEqualPayment() {
        PaymentInitiation decoded = codec.decode(codec.encode(payment));

        assertEquals(payment, decoded);
        assertEquals(PaymentInitiation.class, decoded.getClass());
    }

    @Test
    void decodedStringsAreUtf8WithTheDefaultStringType() {
        PaymentInitiation decoded = codec.decode(codec.encode(payment));

        assertInstanceOf(Utf8.class, decoded.getInstructionId());
        assertEquals("INS-1", decoded.getInstructionId().toString());
    }

    @Test
    void specificAndGenericWriteTheSameBytes() throws IOException {
        GenericRecord generic = (GenericRecord) GenericData.get().deepCopy(PaymentInitiation.getClassSchema(), payment);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new GenericDatumWriter<GenericRecord>(PaymentInitiation.getClassSchema()).write(generic, encoder);
        encoder.flush();

        assertArrayEquals(out.toByteArray(), codec.encode(payment));
        assertEquals(74, out.size());
    }

    @Test
    void genericReaderCanReadSpecificBytesWithoutTheClasses() throws IOException {
        byte[] bytes = codec.encode(payment);

        GenericRecord generic = new GenericDatumReader<GenericRecord>(PaymentInitiation.getClassSchema())
            .read(null, DecoderFactory.get().binaryDecoder(bytes, null));

        assertInstanceOf(GenericData.Record.class, generic);
        assertEquals("Acme BV", ((GenericRecord) generic.get("creditor")).get("name").toString());
    }

    @Test
    void parentPomTrustsTheGeneratedPackages() {
        assertEquals("com.javanibble", System.getProperty("org.apache.avro.SERIALIZABLE_PACKAGES"));
    }

    @Test
    void untrustedClassesAreNotCreated() {
        byte[] bytes = codec.encode(payment);
        ClassSecurityPredicate original = ClassSecurityValidator.getGlobal();
        try {
            // Trust only Avro's built-in list, as if the system property were not set.
            ClassSecurityValidator.setGlobal(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES);
            // A fresh model, because each SpecificData remembers classes it has already trusted.
            PaymentSpecificCodec untrusting = new PaymentSpecificCodec(new SpecificData());

            SecurityException e = assertThrows(SecurityException.class, () -> untrusting.decode(bytes));

            assertTrue(e.getMessage().startsWith(
                "Forbidden com.javanibble.payments.initiation.PaymentInitiation! This class is not trusted"));
        } finally {
            ClassSecurityValidator.setGlobal(original);
        }
    }

    @Test
    void generatedClassesCanBeTrustedOneByOneThroughTheApi() {
        byte[] bytes = codec.encode(payment);
        ClassSecurityPredicate original = ClassSecurityValidator.getGlobal();
        try {
            ClassSecurityValidator.setGlobal(ClassSecurityValidator.composite(
                ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES,
                ClassSecurityValidator.builder()
                    .add("com.javanibble.payments.initiation.PaymentInitiation")
                    .add("com.javanibble.payments.initiation.Creditor")
                    .add("com.javanibble.payments.initiation.Currency")
                    .add("com.javanibble.payments.initiation.Priority")
                    .build()));

            assertEquals(payment, new PaymentSpecificCodec(new SpecificData()).decode(bytes));
        } finally {
            ClassSecurityValidator.setGlobal(original);
        }
    }
}
