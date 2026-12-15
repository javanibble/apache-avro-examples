package com.javanibble.module_10.section_02;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.SystemLimitException;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Module 10.2 – never trust a length in the input.
 */
class LimitedTokenEventReaderTest {

    @TempDir
    Path directory;

    private final LimitedTokenEventReader reader = new LimitedTokenEventReader();

    private static TokenEvent withSubject(String subject) {
        return TokenEvent.newBuilder(TokenEvents.issued("E-1")).setSubject(subject).build();
    }

    @Test
    void limitsComeFromTheModulePom() {
        assertEquals(Map.of(
                "org.apache.avro.limits.string.maxLength", 4_096L,
                "org.apache.avro.limits.bytes.maxLength", 4_096L,
                "org.apache.avro.limits.collectionItems.maxLength", 1_000L,
                "org.apache.avro.limits.decompress.maxLength", 1_048_576L),
            LimitedTokenEventReader.limits());
    }

    @Test
    void ordinaryEventsReadAsUsual() {
        TokenEvent issued = TokenEvents.issued("E-1");

        assertEquals(issued, reader.read(TokenEvents.encode(issued)));
    }

    @Test
    void claimedLengthIsRejectedBeforeAnythingIsRead() throws IOException {
        // Five bytes: a string that claims to be 1 GiB long, then one byte of it.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        encoder.writeLong(1_073_741_823L);
        encoder.flush();
        out.write('x');

        SystemLimitException e = assertThrows(SystemLimitException.class, () -> reader.read(out.toByteArray()));

        assertEquals("String length 1073741823 exceeds maximum allowed", e.getMessage());
    }

    @Test
    void stringAtTheLimitIsRead() {
        String subject = "a".repeat(4_096);

        assertEquals(subject, reader.read(TokenEvents.encode(withSubject(subject))).getSubject());
    }

    @Test
    void realStringOverTheLimitIsRejected() {
        // Every byte is there, so only the limit stops it.
        byte[] data = TokenEvents.encode(withSubject("a".repeat(5_000)));

        SystemLimitException e = assertThrows(SystemLimitException.class, () -> reader.read(data));

        assertEquals("String length 5000 exceeds maximum allowed", e.getMessage());
    }

    @Test
    void writersAreNotLimited() {
        // The service can write an event that it can't read back.
        byte[] data = TokenEvents.encode(withSubject("a".repeat(5_000)));

        assertTrue(data.length > 5_000);
    }

    @Test
    void collectionOverTheLimitIsRejected() {
        List<String> scopes = IntStream.range(0, 1_001).mapToObj(i -> "scope:" + i).toList();
        byte[] data = TokenEvents.encode(TokenEvent.newBuilder(TokenEvents.issued("E-1")).setScopes(scopes).build());

        SystemLimitException e = assertThrows(SystemLimitException.class, () -> reader.read(data));

        assertEquals("Collection length 1001 exceeds the maximum allowed of 1000", e.getMessage());
    }

    @Test
    void decompressionBombIsRejected() throws IOException {
        // 10,000 similar events in one block: tiny once compressed, over 1 MiB once decompressed.
        File bomb = directory.resolve("bomb.avro").toFile();
        writeEvents(bomb, 10_000, 4_000_000);

        SystemLimitException e = assertThrows(SystemLimitException.class, () -> reader.readFile(bomb));

        assertTrue(bomb.length() < 100_000, "compressed size " + bomb.length());
        assertTrue(e.getMessage().startsWith("Buffer size"), e.getMessage());
        assertTrue(e.getMessage().contains("exceeds maximum allowed size"), e.getMessage());
    }

    @Test
    void sameEventsInSmallBlocksAreFine() throws IOException {
        File ledger = directory.resolve("small-blocks.avro").toFile();
        writeEvents(ledger, 10_000, 64_000);

        assertEquals(10_000, reader.readFile(ledger).size());
    }

    @Test
    void readerRefusesToStartWithoutLimits() {
        String saved = System.clearProperty(SystemLimitException.MAX_DECOMPRESS_LENGTH_PROPERTY);
        try {
            IllegalStateException e = assertThrows(IllegalStateException.class, LimitedTokenEventReader::new);

            assertEquals("Avro decoding limits not set: [org.apache.avro.limits.decompress.maxLength]", e.getMessage());
        } finally {
            System.setProperty(SystemLimitException.MAX_DECOMPRESS_LENGTH_PROPERTY, saved);
        }
    }

    private static void writeEvents(File file, int count, int syncInterval) throws IOException {
        try (DataFileWriter<TokenEvent> writer = new DataFileWriter<>(new SpecificDatumWriter<>(TokenEvent.class))) {
            writer.setCodec(CodecFactory.deflateCodec(9));
            writer.setSyncInterval(syncInterval);
            writer.create(TokenEvent.getClassSchema(), file);
            for (int i = 0; i < count; i++) {
                writer.append(TokenEvents.issued("E-" + i));
            }
        }
    }
}
