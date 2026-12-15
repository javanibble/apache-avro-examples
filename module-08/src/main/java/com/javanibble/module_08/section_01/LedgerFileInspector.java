package com.javanibble.module_08.section_01;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Module 8.1 – file anatomy.
 * <p>
 * A container file is a header followed by blocks:
 * <pre>
 * header: 'O' 'b' 'j' 1 | metadata map | 16-byte sync marker
 * block:  record count  | size in bytes | records (perhaps compressed) | sync marker
 * block:  ...
 * </pre>
 * The metadata map holds {@code avro.schema}, {@code avro.codec} and any
 * entries the writer added. The sync marker is random, chosen when the file
 * is created, and repeated after every block. Sections 8.4 and 8.5 rely on it.
 * <p>
 * This class reads the structure by hand, without Avro's file classes, to show
 * that there is nothing more to it. Counts and sizes are Avro {@code long}s:
 * zig-zag variable-length integers, as in Module 1.4.
 */
public final class LedgerFileInspector {

    /** The four bytes every container file starts with. */
    public static final byte[] MAGIC = {'O', 'b', 'j', 1};

    /** The parts of a container file. */
    public record Anatomy(byte[] magic, Map<String, String> metadata, byte[] syncMarker, long headerSize,
                          List<Block> blocks) {

        public long recordCount() {
            return blocks.stream().mapToLong(Block::recordCount).sum();
        }
    }

    /**
     * One block. {@code offset} is where the block starts, {@code dataSize} is the
     * size of its (perhaps compressed) records, and {@code end} is just after its sync marker.
     */
    public record Block(long offset, long recordCount, long dataSize, long end, boolean endsWithSyncMarker) {
    }

    /** Reads the header and walks every block. */
    public Anatomy inspect(File file) {
        ByteBuffer in;
        try {
            in = ByteBuffer.wrap(Files.readAllBytes(file.toPath()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        byte[] magic = bytes(in, 4);
        if (!Arrays.equals(MAGIC, magic)) {
            throw new IllegalArgumentException("Not an Avro container file: " + file);
        }
        Map<String, String> metadata = readMetadata(in);
        byte[] syncMarker = bytes(in, 16);
        long headerSize = in.position();

        List<Block> blocks = new ArrayList<>();
        while (in.hasRemaining()) {
            long offset = in.position();
            long recordCount = readLong(in);
            long dataSize = readLong(in);
            in.position(in.position() + (int) dataSize);
            boolean endsWithSyncMarker = Arrays.equals(syncMarker, bytes(in, 16));
            blocks.add(new Block(offset, recordCount, dataSize, in.position(), endsWithSyncMarker));
        }
        return new Anatomy(magic, metadata, syncMarker, headerSize, List.copyOf(blocks));
    }

    /**
     * Reads the metadata: an Avro map of {@code bytes}, written as blocks of entries
     * and ended by a block of zero entries.
     */
    private static Map<String, String> readMetadata(ByteBuffer in) {
        Map<String, String> metadata = new LinkedHashMap<>();
        for (long count = readLong(in); count != 0; count = readLong(in)) {
            if (count < 0) {          // A negative count is followed by the block's size in bytes.
                count = -count;
                readLong(in);
            }
            for (long i = 0; i < count; i++) {
                String key = new String(bytes(in, (int) readLong(in)), StandardCharsets.UTF_8);
                String value = new String(bytes(in, (int) readLong(in)), StandardCharsets.UTF_8);
                metadata.put(key, value);
            }
        }
        return metadata;
    }

    /** Reads a zig-zag variable-length long. */
    static long readLong(ByteBuffer in) {
        long raw = 0;
        int shift = 0;
        int b;
        do {
            b = in.get() & 0xff;
            raw |= (long) (b & 0x7f) << shift;
            shift += 7;
        } while ((b & 0x80) != 0);
        return (raw >>> 1) ^ -(raw & 1);
    }

    private static byte[] bytes(ByteBuffer in, int length) {
        byte[] bytes = new byte[length];
        in.get(bytes);
        return bytes;
    }
}
