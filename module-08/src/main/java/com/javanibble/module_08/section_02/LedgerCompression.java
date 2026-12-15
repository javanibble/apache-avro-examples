package com.javanibble.module_08.section_02;

import java.io.File;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.javanibble.module_08.support.Ledger;

import org.apache.avro.file.CodecFactory;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 8.2 – compression codecs.
 * <p>
 * Each block is compressed separately, and the header stays uncompressed. So a
 * reader can always read the schema and the codec name, then decompress block
 * by block, and a split reader (Section 8.4) can start at any block.
 * <p>
 * Avro 1.12.2 offers six codecs, named in {@code avro.codec}:
 * <table>
 *   <caption>Codecs</caption>
 *   <tr><th>Name</th><th>Library</th></tr>
 *   <tr><td>{@code null}</td><td>None: no compression</td></tr>
 *   <tr><td>{@code deflate}</td><td>The JDK</td></tr>
 *   <tr><td>{@code bzip2}</td><td>Commons Compress, which Avro already depends on</td></tr>
 *   <tr><td>{@code snappy}</td><td>{@code org.xerial.snappy:snappy-java}</td></tr>
 *   <tr><td>{@code xz}</td><td>{@code org.tukaani:xz}</td></tr>
 *   <tr><td>{@code zstandard}</td><td>{@code com.github.luben:zstd-jni}</td></tr>
 * </table>
 * The last three are optional dependencies of Avro, so this module's POM adds
 * them. Without them, those codecs fail when used: Avro reports
 * {@code Unrecognized codec: snappy}, and {@code xz} and {@code zstandard} throw
 * {@code NoClassDefFoundError}. Snappy and Zstandard load native code; the
 * module's Surefire configuration allows that.
 */
public final class LedgerCompression {

    /** Every codec name Avro 1.12.2 understands. */
    public static final List<String> CODECS = List.of("null", "deflate", "bzip2", "snappy", "xz", "zstandard");

    /** Writes the entries with the named codec and returns the file size. */
    public long write(File file, String codec, List<GenericRecord> entries, int syncInterval) {
        return write(file, CodecFactory.fromString(codec), entries, syncInterval);
    }

    /** Writes the entries with the given codec, such as {@code CodecFactory.deflateCodec(9)}, and returns the file size. */
    public long write(File file, CodecFactory codec, List<GenericRecord> entries, int syncInterval) {
        return Ledger.write(file, entries, codec, syncInterval).length();
    }

    /** Writes the same entries with every codec and returns each file's size, in {@link #CODECS} order. */
    public Map<String, Long> compare(Path directory, List<GenericRecord> entries) {
        Map<String, Long> sizes = new LinkedHashMap<>();
        for (String codec : CODECS) {
            sizes.put(codec, write(directory.resolve(codec + ".avro").toFile(), codec, entries, 0));
        }
        return sizes;
    }
}
