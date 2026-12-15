package com.javanibble.module_10.section_02;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.javanibble.tokens.TokenEvent;

import org.apache.avro.SystemLimitException;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.specific.SpecificDatumReader;

/**
 * Module 10.2 – decoding limits.
 * <p>
 * Never trust a length in the input. Strings, bytes, arrays and maps are
 * written with their length first, so a few bytes can claim a huge value, and a
 * few kilobytes of compressed data can expand to megabytes. Avro 1.12.2 already
 * refuses a length longer than the remaining input. The limits go further: they
 * cap what any input may make the reader allocate, however much of it there is.
 * <table>
 *   <caption>Limits</caption>
 *   <tr><th>System property</th><th>Caps</th><th>Default</th></tr>
 *   <tr><td>{@code org.apache.avro.limits.string.maxLength}</td><td>One string, in bytes</td><td>About 2 GB</td></tr>
 *   <tr><td>{@code org.apache.avro.limits.bytes.maxLength}</td><td>One {@code bytes} value</td><td>About 2 GB</td></tr>
 *   <tr><td>{@code org.apache.avro.limits.collectionItems.maxLength}</td><td>Items in one array or map</td><td>About 2 billion</td></tr>
 *   <tr><td>{@code org.apache.avro.limits.decompress.maxLength}</td><td>One decompressed block</td><td>200 MiB, or a quarter of the heap if smaller</td></tr>
 * </table>
 * Avro reads these properties once, when {@link SystemLimitException} is loaded,
 * so they must be set when the JVM starts: on the command line, or here in the
 * module's Surefire configuration. This reader refuses to start without them,
 * so a deployment can't forget them silently.
 * <p>
 * The limits apply only to reading. A writer can still produce a value that its
 * own readers will refuse.
 */
public final class LimitedTokenEventReader {

    /** The properties this reader requires. */
    public static final List<String> REQUIRED_LIMITS = List.of(
        SystemLimitException.MAX_STRING_LENGTH_PROPERTY,
        SystemLimitException.MAX_BYTES_LENGTH_PROPERTY,
        SystemLimitException.MAX_COLLECTION_LENGTH_PROPERTY,
        SystemLimitException.MAX_DECOMPRESS_LENGTH_PROPERTY);

    private final SpecificDatumReader<TokenEvent> reader = new SpecificDatumReader<>(TokenEvent.class);

    /** Creates a reader, after checking that every limit is set. */
    public LimitedTokenEventReader() {
        List<String> missing = REQUIRED_LIMITS.stream().filter(property -> System.getProperty(property) == null).toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Avro decoding limits not set: " + missing);
        }
    }

    /** The limits as configured. */
    public static Map<String, Long> limits() {
        Map<String, Long> limits = new LinkedHashMap<>();
        REQUIRED_LIMITS.forEach(property -> limits.put(property, Long.parseLong(System.getProperty(property))));
        return limits;
    }

    /** Reads one event in plain binary. */
    public TokenEvent read(byte[] data) {
        try {
            return reader.read(null, DecoderFactory.get().binaryDecoder(data, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads every event in a container file. */
    public List<TokenEvent> readFile(File file) {
        List<TokenEvent> events = new ArrayList<>();
        try (DataFileReader<TokenEvent> fileReader = new DataFileReader<>(file, reader)) {
            fileReader.forEach(events::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return events;
    }
}
