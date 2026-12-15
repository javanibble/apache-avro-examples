package com.javanibble.module_08.section_03;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import com.javanibble.module_08.section_01.LedgerFileInspector;
import com.javanibble.module_08.section_01.LedgerFileInspector.Anatomy;
import com.javanibble.module_08.section_01.LedgerFileInspector.Block;
import com.javanibble.module_08.support.Ledger;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Module 8.3 – files can grow without rewriting.
 */
class LedgerMergerTest {

    @TempDir
    Path directory;

    private final LedgerMerger merger = new LedgerMerger();
    private final LedgerFileInspector inspector = new LedgerFileInspector();

    private File ledger(String name, long firstId, int count, CodecFactory codec) {
        return Ledger.write(directory.resolve(name).toFile(), Ledger.entries(firstId, count), codec, 2_048);
    }

    private static List<Long> ids(long first, long end) {
        return LongStream.range(first, end).boxed().toList();
    }

    @Test
    void appendAddsEntriesAtTheEnd() {
        File ledger = ledger("ledger.avro", 0, 100, CodecFactory.deflateCodec(6));

        merger.append(ledger, Ledger.entries(100, 50));

        assertEquals(ids(0, 150), Ledger.readIds(ledger));
    }

    @Test
    void appendLeavesExistingBytesAlone() throws IOException {
        File ledger = ledger("ledger.avro", 0, 100, CodecFactory.deflateCodec(6));
        byte[] before = Files.readAllBytes(ledger.toPath());

        merger.append(ledger, Ledger.entries(100, 50));

        byte[] after = Files.readAllBytes(ledger.toPath());
        assertTrue(after.length > before.length);
        assertArrayEquals(before, Arrays.copyOf(after, before.length));
    }

    @Test
    void appendKeepsTheFilesCodecAndSyncMarker() {
        File ledger = ledger("ledger.avro", 0, 100, CodecFactory.deflateCodec(6));
        byte[] syncMarker = inspector.inspect(ledger).syncMarker();

        merger.append(ledger, Ledger.entries(100, 50), CodecFactory.snappyCodec());

        assertEquals("deflate", Ledger.metadata(ledger, "avro.codec"));
        Anatomy anatomy = inspector.inspect(ledger);
        assertArrayEquals(syncMarker, anatomy.syncMarker());
        assertTrue(anatomy.blocks().stream().allMatch(Block::endsWithSyncMarker));
    }

    @Test
    void mergeKeepsTheOrderOfTheFiles() throws IOException {
        File january = ledger("january.avro", 0, 300, CodecFactory.deflateCodec(6));
        File february = ledger("february.avro", 300, 200, CodecFactory.deflateCodec(6));
        File merged = directory.resolve("merged.avro").toFile();

        merger.merge(List.of(january, february), merged, CodecFactory.deflateCodec(6));

        assertEquals(ids(0, 500), Ledger.readIds(merged));
    }

    @Test
    void sameCodecCopiesBlocksAsTheyAre() throws IOException {
        File january = ledger("january.avro", 0, 300, CodecFactory.deflateCodec(6));
        File february = ledger("february.avro", 300, 200, CodecFactory.deflateCodec(6));
        File merged = directory.resolve("merged.avro").toFile();

        merger.merge(List.of(january, february), merged, CodecFactory.deflateCodec(6));

        // The compressed blocks arrive unchanged: same number, same sizes.
        List<Long> inputBlocks = Stream.of(january, february)
            .flatMap(file -> inspector.inspect(file).blocks().stream())
            .map(Block::dataSize).toList();
        assertEquals(inputBlocks, inspector.inspect(merged).blocks().stream().map(Block::dataSize).toList());
    }

    @Test
    void differentCodecsAreRecompressed() throws IOException {
        File deflated = ledger("deflated.avro", 0, 300, CodecFactory.deflateCodec(6));
        File snappy = ledger("snappy.avro", 300, 200, CodecFactory.snappyCodec());
        File merged = directory.resolve("merged.avro").toFile();

        merger.merge(List.of(deflated, snappy), merged, CodecFactory.zstandardCodec(3));

        assertEquals("zstandard", Ledger.metadata(merged, "avro.codec"));
        assertEquals(ids(0, 500), Ledger.readIds(merged));
    }

    @Test
    void mergeNeedsEqualSchemas() {
        File ledger = ledger("ledger.avro", 0, 100, CodecFactory.nullCodec());
        File withBranch = otherSchemaFile("with-branch.avro", Ledger.SCHEMA.toString().replace(
            "{\"name\":\"currency\",\"type\":\"string\"}",
            "{\"name\":\"currency\",\"type\":\"string\"},{\"name\":\"branch\",\"type\":\"string\",\"default\":\"HQ\"}"));

        IOException e = assertThrows(IOException.class,
            () -> merger.merge(List.of(ledger, withBranch), directory.resolve("merged.avro").toFile(),
                CodecFactory.nullCodec()));

        assertTrue(e.getMessage().startsWith("Schema from file"));
        assertTrue(e.getMessage().endsWith("does not match"));
    }

    @Test
    void documentationIsNotPartOfSchemaEquality() throws IOException {
        File ledger = ledger("ledger.avro", 0, 100, CodecFactory.nullCodec());
        File otherDoc = otherSchemaFile("other-doc.avro",
            Ledger.SCHEMA.toString().replace("One posting in a bank's transaction ledger.", "A ledger posting."));
        File merged = directory.resolve("merged.avro").toFile();

        merger.merge(List.of(ledger, otherDoc), merged, CodecFactory.nullCodec());

        assertEquals(200, Ledger.readIds(merged).size());
    }

    /** Writes entries 100 to 199 with a variant of the ledger schema. */
    private File otherSchemaFile(String name, String schemaJson) {
        Schema schema = SchemaParser.parseSingle(schemaJson);
        File file = directory.resolve(name).toFile();
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>(schema))) {
            writer.create(schema, file);
            for (GenericRecord entry : Ledger.entries(100, 100)) {
                GenericRecord copy = new GenericData.Record(schema);
                schema.getFields().forEach(field -> copy.put(field.name(),
                    entry.hasField(field.name()) ? entry.get(field.name()) : "HQ"));
                writer.append(copy);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return file;
    }
}
