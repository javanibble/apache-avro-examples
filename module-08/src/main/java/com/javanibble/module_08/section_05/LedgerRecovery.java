package com.javanibble.module_08.section_05;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 8.5 – damaged files.
 * <p>
 * Damage is limited to a block. When a block can't be read, a reader can
 * give up on it and call {@link DataFileReader#sync(long)} just past the
 * block's start, which moves it to the next intact sync marker and the block
 * after it. {@link DataFileReader#previousSync()} gives the damaged block's start.
 * <p>
 * How much is lost depends on what was damaged:
 * <ul>
 *   <li><b>Data inside a compressed block.</b> With a codec such as
 *       {@code snappy}, the whole block fails to decompress before any of its
 *       records is returned, so exactly that block is lost.</li>
 *   <li><b>A sync marker.</b> The block before the marker fails its check. The
 *       search for the next marker then also passes over the intact block after
 *       it, so two blocks are lost.</li>
 * </ul>
 * Without compression, or with a codec that doesn't notice damage, a block
 * may instead fail part-way through, after returning some records, or not fail
 * at all and return wrong values. Avro has no checksum of its own.
 * <p>
 * The {@code repair} command in {@code avro-tools} uses the same idea, and can
 * also save the readable records of a block that fails part-way.
 */
public final class LedgerRecovery {

    /** The entries that could be read, and how many times a block had to be skipped. */
    public record Recovered(List<GenericRecord> entries, int damagedBlocks) {
    }

    /** Reads every entry, and fails at the first damaged block. */
    public List<GenericRecord> readStrictly(File file) {
        List<GenericRecord> entries = new ArrayList<>();
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            reader.forEach(entries::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return entries;
    }

    /** Reads every entry it can, skipping damaged blocks. */
    public Recovered recover(File file) {
        List<GenericRecord> entries = new ArrayList<>();
        int damagedBlocks = 0;
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            while (true) {
                try {
                    if (!reader.hasNext()) {
                        break;
                    }
                    entries.add(reader.next());
                } catch (AvroRuntimeException e) {
                    damagedBlocks++;
                    reader.sync(reader.previousSync() + 1);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Recovered(List.copyOf(entries), damagedBlocks);
    }
}
