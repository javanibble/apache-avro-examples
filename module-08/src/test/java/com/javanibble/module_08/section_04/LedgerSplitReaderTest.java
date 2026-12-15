package com.javanibble.module_08.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.LongStream;

import com.javanibble.module_08.section_01.LedgerFileInspector;
import com.javanibble.module_08.section_01.LedgerFileInspector.Anatomy;
import com.javanibble.module_08.section_01.LedgerFileInspector.Block;
import com.javanibble.module_08.section_04.LedgerSplitReader.Split;
import com.javanibble.module_08.support.Ledger;

import org.apache.avro.file.CodecFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Module 8.4 – sync markers allow parallel reads.
 */
class LedgerSplitReaderTest {

    @TempDir
    Path directory;

    private final LedgerSplitReader splitReader = new LedgerSplitReader();
    private File ledger;
    private Anatomy anatomy;

    @BeforeEach
    void writeLedger() {
        ledger = Ledger.write(directory.resolve("ledger.avro").toFile(), Ledger.entries(0, 1_000),
            CodecFactory.deflateCodec(6), 2_048);
        anatomy = new LedgerFileInspector().inspect(ledger);
    }

    /** The ID of the first entry in each block. */
    private Set<Long> firstIdsOfBlocks() {
        Set<Long> firstIds = new HashSet<>();
        long next = 0;
        for (Block block : anatomy.blocks()) {
            firstIds.add(next);
            next += block.recordCount();
        }
        return firstIds;
    }

    @Test
    void splitsCoverTheFileWithoutGaps() {
        List<Split> splits = LedgerSplitReader.splits(10_000, 3);

        assertEquals(List.of(new Split(0, 3_333), new Split(3_333, 6_666), new Split(6_666, 10_000)), splits);
    }

    @ParameterizedTest(name = "{0} workers")
    @ValueSource(ints = {1, 2, 3, 7, 16, 100})
    void everyEntryIsReadExactlyOnce(int workers) {
        List<Long> all = new ArrayList<>();
        splitReader.readInParallel(ledger, workers).forEach(all::addAll);

        assertEquals(1_000, all.size());
        assertEquals(LongStream.range(0, 1_000).boxed().toList(), all.stream().sorted().toList());
    }

    @Test
    void eachSplitReadsWholeBlocks() {
        Set<Long> blockStarts = firstIdsOfBlocks();

        for (List<Long> ids : splitReader.readInParallel(ledger, 7)) {
            if (!ids.isEmpty()) {
                assertTrue(blockStarts.contains(ids.getFirst()), "split starts mid-block at " + ids.getFirst());
            }
        }
    }

    @Test
    void syncMovesToTheNextBlock() {
        Block first = anatomy.blocks().getFirst();

        // Starting one byte into the first block skips all of it.
        List<Long> ids = splitReader.readSplit(ledger, new Split(first.offset() + 1, ledger.length()));

        assertEquals(first.recordCount(), (long) ids.getFirst());
        assertEquals(1_000 - first.recordCount(), ids.size());
    }

    @Test
    void blockBelongsToTheSplitWhereItsSyncMarkerStarts() {
        // The header's sync marker, just before the first block, starts 16 bytes before it.
        long markerStart = anatomy.headerSize() - 16;
        long firstBlockRecords = anatomy.blocks().getFirst().recordCount();

        assertEquals(List.of(), splitReader.readSplit(ledger, new Split(0, markerStart)));
        assertEquals(firstBlockRecords, splitReader.readSplit(ledger, new Split(0, markerStart + 1)).size());
    }

    @Test
    void moreSplitsThanBlocksLeavesSomeEmpty() {
        List<List<Long>> splits = splitReader.readInParallel(ledger, 100);

        assertTrue(anatomy.blocks().size() < 100);
        assertEquals(anatomy.blocks().size(), splits.stream().filter(ids -> !ids.isEmpty()).count());
    }
}
