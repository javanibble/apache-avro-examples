package com.javanibble.module_08.section_05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.LongStream;

import com.javanibble.module_08.section_01.LedgerFileInspector;
import com.javanibble.module_08.section_01.LedgerFileInspector.Block;
import com.javanibble.module_08.section_05.LedgerRecovery.Recovered;
import com.javanibble.module_08.support.Ledger;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.tool.DataFileRepairTool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Module 8.5 – damage is limited to a block.
 */
class LedgerRecoveryTest {

    @TempDir
    Path directory;

    private final LedgerRecovery recovery = new LedgerRecovery();
    private File ledger;
    private List<Block> blocks;

    @BeforeEach
    void writeLedger() {
        ledger = Ledger.write(directory.resolve("ledger.avro").toFile(), Ledger.entries(0, 1_000),
            CodecFactory.snappyCodec(), 2_048);
        blocks = new LedgerFileInspector().inspect(ledger).blocks();
    }

    /** Flips {@code length} bytes, starting at {@code position}, as a bad disk or a broken copy might. */
    private void damage(long position, int length) throws IOException {
        byte[] bytes = Files.readAllBytes(ledger.toPath());
        for (int i = 0; i < length; i++) {
            bytes[(int) position + i] ^= 0x5a;
        }
        Files.write(ledger.toPath(), bytes);
    }

    /** Damages the compressed records in the middle of a block. */
    private void damageData(int blockIndex) throws IOException {
        Block block = blocks.get(blockIndex);
        damage((block.offset() + block.end() - 16) / 2, 8);
    }

    /** The IDs of the entries in the given blocks. */
    private List<Long> idsIn(int firstBlock, int lastBlock) {
        long first = blocks.subList(0, firstBlock).stream().mapToLong(Block::recordCount).sum();
        long count = blocks.subList(firstBlock, lastBlock + 1).stream().mapToLong(Block::recordCount).sum();
        return LongStream.range(first, first + count).boxed().toList();
    }

    private static List<Long> ids(List<GenericRecord> entries) {
        return entries.stream().map(entry -> (Long) entry.get("entryId")).toList();
    }

    @Test
    void intactFileRecoversEverything() {
        Recovered recovered = recovery.recover(ledger);

        assertEquals(1_000, recovered.entries().size());
        assertEquals(0, recovered.damagedBlocks());
    }

    @Test
    void strictReaderStopsAtTheDamage() throws IOException {
        damageData(2);

        AvroRuntimeException e = assertThrows(AvroRuntimeException.class, () -> recovery.readStrictly(ledger));

        assertInstanceOf(IOException.class, e.getCause());
    }

    @Test
    void damagedDataCostsExactlyItsBlock() throws IOException {
        damageData(2);

        Recovered recovered = recovery.recover(ledger);

        assertEquals(1, recovered.damagedBlocks());
        List<Long> lost = idsIn(2, 2);
        assertEquals(1_000 - lost.size(), recovered.entries().size());
        assertTrue(ids(recovered.entries()).stream().noneMatch(lost::contains));
    }

    @Test
    void eachDamagedBlockIsSkippedSeparately() throws IOException {
        damageData(2);
        damageData(10);

        Recovered recovered = recovery.recover(ledger);

        assertEquals(2, recovered.damagedBlocks());
        assertEquals(1_000 - idsIn(2, 2).size() - idsIn(10, 10).size(), recovered.entries().size());
    }

    @Test
    void damagedSyncMarkerCostsTwoBlocks() throws IOException {
        // The marker that ends block 2. Block 2 fails its check, and the search for
        // the next marker passes over the intact block 3.
        damage(blocks.get(2).end() - 16, 16);

        Recovered recovered = recovery.recover(ledger);

        assertEquals(1, recovered.damagedBlocks());
        assertEquals(1_000 - idsIn(2, 3).size(), recovered.entries().size());
        assertTrue(ids(recovered.entries()).stream().noneMatch(idsIn(2, 3)::contains));
    }

    @Test
    void repairToolRecoversTheSameEntries() throws Exception {
        damageData(2);
        File repaired = directory.resolve("repaired.avro").toFile();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        int exitCode = new DataFileRepairTool().run(new ByteArrayInputStream(new byte[0]),
            new PrintStream(out), new PrintStream(new ByteArrayOutputStream()),
            List.of("-o", "all", ledger.getPath(), repaired.getPath()));

        assertEquals(0, exitCode);
        assertTrue(out.toString().contains("Number of corrupt blocks: 1"), out.toString());
        assertEquals(ids(recovery.recover(ledger).entries()), Ledger.readIds(repaired));
    }
}
