package com.javanibble.module_10.section_04;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import com.javanibble.tokens.TokenEvent;

import org.apache.avro.io.BinaryDecoder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.specific.SpecificDatumWriter;

/**
 * Module 10.4 – reusing objects.
 * <p>
 * Reuse saves memory allocation. Avro lets you pass back what it gave you:
 * <ul>
 *   <li>{@code EncoderFactory.binaryEncoder(out, reuse)} and
 *       {@code DecoderFactory.binaryDecoder(bytes, reuse)} reconfigure the
 *       encoder or decoder you pass in, with its buffer;</li>
 *   <li>{@code DatumReader.read(reuse, decoder)} fills the record you pass in,
 *       and reuses its arrays too.</li>
 * </ul>
 * For a service decoding thousands of events a second, that means less garbage.
 * It has two risks:
 * <ul>
 *   <li><b>Holding a record.</b> {@link #decode} returns the same object every
 *       time, so a caller that keeps it sees it change on the next call. Copy it
 *       with {@code TokenEvent.newBuilder(event).build()} to keep it.</li>
 *   <li><b>Sharing between threads.</b> Encoders, decoders and reused records
 *       hold state, so this class is not thread-safe. Give each thread its own
 *       instance, for example with {@link #forCurrentThread()}.</li>
 * </ul>
 */
public final class ReusableTokenEventCodec {

    private static final ThreadLocal<ReusableTokenEventCodec> PER_THREAD =
        ThreadLocal.withInitial(ReusableTokenEventCodec::new);

    private final SpecificDatumWriter<TokenEvent> writer = new SpecificDatumWriter<>(TokenEvent.class);
    private final SpecificDatumReader<TokenEvent> reader = new SpecificDatumReader<>(TokenEvent.class);
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private BinaryEncoder encoder;
    private BinaryDecoder decoder;
    private TokenEvent reused;

    /** The calling thread's own codec. */
    public static ReusableTokenEventCodec forCurrentThread() {
        return PER_THREAD.get();
    }

    /** Writes an event, reusing the output buffer and the encoder. */
    public byte[] encode(TokenEvent event) {
        out.reset();
        encoder = EncoderFactory.get().binaryEncoder(out, encoder);
        try {
            writer.write(event, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Reads an event into the same {@code TokenEvent} as last time. Don't keep the result. */
    public TokenEvent decode(byte[] data) {
        decoder = DecoderFactory.get().binaryDecoder(data, decoder);
        try {
            reused = reader.read(reused, decoder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return reused;
    }

    /** Reads an event into a new object, with a new decoder: safe to keep, but more garbage. */
    public TokenEvent decodeFresh(byte[] data) {
        try {
            return reader.read(null, DecoderFactory.get().binaryDecoder(data, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    BinaryEncoder encoder() {
        return encoder;
    }

    BinaryDecoder decoder() {
        return decoder;
    }
}
