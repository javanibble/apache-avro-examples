package com.javanibble.module_08.section_02;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import com.javanibble.module_08.section_01.LedgerFileInspector;
import com.javanibble.module_08.section_01.LedgerFileInspector.Anatomy;
import com.javanibble.module_08.support.Ledger;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.SchemaParser;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Module 8.2 – each block is compressed separately.
 */
class LedgerCompressionTest {

    static final List<String> CODECS = LedgerCompression.CODECS;
    private static final List<GenericRecord> ENTRIES = Ledger.entries(0, 1_000);

    @TempDir
    Path directory;

    private final LedgerCompression compression = new LedgerCompression();

    private File file(String name) {
        return directory.resolve(name + ".avro").toFile();
    }

    @ParameterizedTest
    @FieldSource("CODECS")
    void everyCodecReadsBackEveryEntry(String codec) {
        File file = file(codec);
        compression.write(file, codec, ENTRIES, 0);

        assertEquals(LongStream.range(0, 1_000).boxed().toList(), Ledger.readIds(file));
    }

    @ParameterizedTest
    @FieldSource("CODECS")
    void codecIsNamedInTheHeader(String codec) {
        File file = file(codec);
        compression.write(file, codec, ENTRIES, 0);

        // The reader takes the codec from here, so it needs no setting of its own.
        assertEquals(codec, Ledger.metadata(file, "avro.codec"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"deflate", "bzip2", "snappy", "xz", "zstandard"})
    void everyCodecShrinksTheLedger(String codec) {
        Map<String, Long> sizes = compression.compare(directory, ENTRIES);

        assertTrue(sizes.get(codec) < sizes.get("null") / 2, codec + ": " + sizes);
    }

    @Test
    void comparisonListsEveryCodec() {
        assertEquals(CODECS, List.copyOf(compression.compare(directory, ENTRIES).keySet()));
    }

    @Test
    void headerIsNeverCompressed() {
        File file = file("zstandard");
        compression.write(file, "zstandard", ENTRIES, 0);

        Anatomy anatomy = new LedgerFileInspector().inspect(file);

        assertArrayEquals(LedgerFileInspector.MAGIC, anatomy.magic());
        assertEquals(Ledger.SCHEMA, SchemaParser.parseSingle(anatomy.metadata().get("avro.schema")));
    }

    @Test
    void smallBlocksCompressBadly() {
        // Each block starts again with an empty dictionary, so small blocks repeat less.
        long largeBlocks = compression.write(file("large"), "deflate", ENTRIES, 0);
        long smallBlocks = compression.write(file("small"), "deflate", ENTRIES, 256);

        assertTrue(smallBlocks > 2 * largeBlocks, smallBlocks + " vs " + largeBlocks);
    }

    @Test
    void deflateLevelTradesSpeedForSize() {
        long fastest = compression.write(file("deflate-1"), CodecFactory.deflateCodec(1), ENTRIES, 0);
        long smallest = compression.write(file("deflate-9"), CodecFactory.deflateCodec(9), ENTRIES, 0);

        assertTrue(smallest < fastest);
    }

    @Test
    void unknownCodecIsRejected() {
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class, () -> CodecFactory.fromString("lz4"));

        assertEquals("Unrecognized codec: lz4", e.getMessage());
    }

    @ParameterizedTest(name = "{0} needs {1}")
    @CsvSource({
        "snappy,    org.xerial.snappy.Snappy",
        "xz,        org.tukaani.xz.XZ",
        "zstandard, com.github.luben.zstd.Zstd"
    })
    void optionalCodecsNeedTheirLibrary(String codec, String libraryClass) {
        assertDoesNotThrow(() -> Class.forName(libraryClass), codec + " needs the dependency in the module POM");
    }
}
