package com.javanibble.module_08.section_01;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.javanibble.module_08.section_01.LedgerFileInspector.Anatomy;
import com.javanibble.module_08.section_01.LedgerFileInspector.Block;
import com.javanibble.module_08.support.Ledger;

import org.apache.avro.SchemaParser;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Module 8.1 – a file is a header followed by blocks.
 */
class LedgerFileInspectorTest {

    @TempDir
    Path directory;

    private final LedgerFileInspector inspector = new LedgerFileInspector();

    private File ledger(String name, int syncInterval) {
        return Ledger.write(directory.resolve(name).toFile(), Ledger.entries(0, 1_000), CodecFactory.nullCodec(),
            syncInterval, Map.of("ledger.source", "core-banking"));
    }

    @Test
    void fileStartsWithObjAndVersionOne() {
        assertArrayEquals(new byte[] {0x4f, 0x62, 0x6a, 0x01}, inspector.inspect(ledger("ledger.avro", 0)).magic());
    }

    @Test
    void headerHoldsTheSchemaTheCodecAndYourOwnMetadata() {
        Map<String, String> metadata = inspector.inspect(ledger("ledger.avro", 0)).metadata();

        assertEquals(Set.of("avro.schema", "avro.codec", "ledger.source"), metadata.keySet());
        assertEquals("null", metadata.get("avro.codec"));
        assertEquals("core-banking", metadata.get("ledger.source"));
        assertEquals(Ledger.SCHEMA, SchemaParser.parseSingle(metadata.get("avro.schema")));
    }

    @Test
    void syncMarkerEndsEveryBlock() {
        Anatomy anatomy = inspector.inspect(ledger("ledger.avro", 2_048));

        assertEquals(16, anatomy.syncMarker().length);
        assertTrue(anatomy.blocks().stream().allMatch(Block::endsWithSyncMarker));
    }

    @Test
    void eachFileHasItsOwnRandomSyncMarker() {
        byte[] first = inspector.inspect(ledger("first.avro", 0)).syncMarker();
        byte[] second = inspector.inspect(ledger("second.avro", 0)).syncMarker();

        assertFalse(Arrays.equals(first, second));
    }

    @Test
    void blocksHoldEveryRecord() {
        assertEquals(1_000, inspector.inspect(ledger("ledger.avro", 2_048)).recordCount());
    }

    @Test
    void headerAndBlocksFillTheWholeFile() {
        File file = ledger("ledger.avro", 2_048);
        Anatomy anatomy = inspector.inspect(file);
        List<Block> blocks = anatomy.blocks();

        assertEquals(anatomy.headerSize(), blocks.getFirst().offset());
        for (int i = 1; i < blocks.size(); i++) {
            assertEquals(blocks.get(i - 1).end(), blocks.get(i).offset());
        }
        assertEquals(file.length(), blocks.getLast().end());
    }

    @Test
    void syncIntervalSetsTheBlockSize() {
        Anatomy defaultBlocks = inspector.inspect(ledger("default.avro", 0));
        Anatomy smallBlocks = inspector.inspect(ledger("small.avro", 2_048));

        assertTrue(smallBlocks.blocks().size() > 10 * defaultBlocks.blocks().size());
        // A block ends at the first record that takes it to the interval, so only the last is smaller.
        List<Block> full = smallBlocks.blocks().subList(0, smallBlocks.blocks().size() - 1);
        assertTrue(full.stream().allMatch(block -> block.dataSize() >= 2_048));
    }

    @Test
    void emptyLedgerIsJustAHeader() {
        File empty = Ledger.write(directory.resolve("empty.avro").toFile(), List.of(), CodecFactory.nullCodec(), 0);

        Anatomy anatomy = inspector.inspect(empty);

        assertEquals(List.of(), anatomy.blocks());
        assertEquals(empty.length(), anatomy.headerSize());
    }

    @Test
    void readerPositionsAgreeWithTheInspector() throws IOException {
        File file = ledger("ledger.avro", 2_048);
        Anatomy anatomy = inspector.inspect(file);

        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            reader.sync(0);
            assertEquals(anatomy.blocks().getFirst().offset(), reader.previousSync());
        }
    }

    @Test
    void otherFilesAreRejected() throws IOException {
        File notAvro = Files.writeString(directory.resolve("ledger.csv"), "entryId,amount\n1,1000\n").toFile();

        assertThrows(IllegalArgumentException.class, () -> inspector.inspect(notAvro));
    }

    @Test
    void countsAndSizesAreZigZagVarints() {
        assertEquals(0, LedgerFileInspector.readLong(ByteBuffer.wrap(new byte[] {0x00})));
        assertEquals(-1, LedgerFileInspector.readLong(ByteBuffer.wrap(new byte[] {0x01})));
        assertEquals(64, LedgerFileInspector.readLong(ByteBuffer.wrap(new byte[] {(byte) 0x80, 0x01})));
    }
}
