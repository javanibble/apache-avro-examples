package com.javanibble.module_04.section_02;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import com.javanibble.payments.initiation.PaymentInitiation;

import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificData;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;

/**
 * Module 4.2 – reading and writing specific records.
 * <p>
 * {@link SpecificDatumWriter} and {@link SpecificDatumReader} are the
 * generated-class versions of the generic writer and reader from Module 1.3.
 * The bytes are exactly the same: generated classes change the Java API, not
 * the format.
 * <p>
 * Generated classes must be trusted. To decode a {@code PaymentInitiation},
 * the reader finds the class for each named type by name and creates it, and
 * the nested {@code Creditor} and the enums too. A schema from outside could
 * name any class, so Avro 1.12.2 only creates classes in trusted packages. The
 * parent POM trusts {@code com.javanibble} by setting the system property
 * {@code org.apache.avro.SERIALIZABLE_PACKAGES} for every test run. Without it,
 * decoding throws {@link SecurityException}. Section 10.1 covers this in full.
 * <p>
 * Decoded strings are {@code Utf8}, because this schema was compiled with the
 * default {@code stringType}, {@code CharSequence}. Section 4.3 changes that.
 */
public final class PaymentSpecificCodec {

    private final SpecificDatumWriter<PaymentInitiation> writer;
    private final SpecificDatumReader<PaymentInitiation> reader;

    /** Uses the data model shared by every generated class. */
    public PaymentSpecificCodec() {
        this(SpecificData.get());
    }

    /**
     * Uses a data model of your own. Each {@link SpecificData} caches the classes
     * it has already found, so a fresh one looks every class up again.
     */
    public PaymentSpecificCodec(SpecificData model) {
        this.writer = new SpecificDatumWriter<>(PaymentInitiation.getClassSchema(), model);
        this.reader = new SpecificDatumReader<>(PaymentInitiation.getClassSchema(), PaymentInitiation.getClassSchema(), model);
    }

    public byte[] encode(PaymentInitiation payment) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            writer.write(payment, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * Decodes bytes written with the {@code PaymentInitiation} schema.
     *
     * @throws SecurityException if the generated classes are not in a trusted package
     */
    public PaymentInitiation decode(byte[] bytes) {
        BinaryDecoder decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        try {
            return reader.read(null, decoder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
