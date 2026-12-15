package com.javanibble.module_08.support;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.file.CodecFactory;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;

/**
 * Creates ledger entries and writes and reads ledger files, so that each
 * section can concentrate on one part of the container file format. Module 1.5
 * introduces {@link DataFileWriter} and {@link DataFileReader}.
 * <p>
 * Every entry is generated from its {@code entryId}, so tests can check that
 * no entry is lost or read twice just by looking at the IDs.
 */
public final class Ledger {

    public static final Schema SCHEMA = load("/schemas/ledger-entry.avsc");

    private static final List<String> ACCOUNTS =
        List.of("NL91ABNA0417164300", "DE89370400440532013000", "GB29NWBK60161331926819");
    private static final List<String> DESCRIPTIONS =
        List.of("SEPA transfer", "Card payment", "Direct debit", "Interest");
    private static final long FIRST_BOOKING = 1_797_327_000_000L; // 2026-12-15T08:10:00Z

    private Ledger() {
    }

    /** The entry with the given ID: credits for even IDs, debits for odd ones. */
    public static GenericRecord entry(long entryId) {
        GenericRecord entry = new GenericData.Record(SCHEMA);
        entry.put("entryId", entryId);
        entry.put("accountId", ACCOUNTS.get((int) (entryId % ACCOUNTS.size())));
        entry.put("amountInCents", (entryId % 2 == 0 ? 1 : -1) * (1_000 + entryId * 37));
        entry.put("currency", "EUR");
        entry.put("description", DESCRIPTIONS.get((int) (entryId % DESCRIPTIONS.size())));
        entry.put("bookedAt", FIRST_BOOKING + entryId * 60_000);
        return entry;
    }

    /** {@code count} consecutive entries, starting at {@code firstId}. */
    public static List<GenericRecord> entries(long firstId, int count) {
        return LongStream.range(firstId, firstId + count).mapToObj(Ledger::entry).toList();
    }

    /**
     * Writes a ledger file.
     *
     * @param syncInterval the approximate number of bytes per block; 0 keeps Avro's default of 64,000
     * @param metadata     extra header entries, added before the file is created
     */
    public static File write(File file, List<GenericRecord> entries, CodecFactory codec, int syncInterval,
                             Map<String, String> metadata) {
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>(SCHEMA))) {
            writer.setCodec(codec);
            if (syncInterval > 0) {
                writer.setSyncInterval(syncInterval);
            }
            metadata.forEach(writer::setMeta);
            writer.create(SCHEMA, file);
            for (GenericRecord entry : entries) {
                writer.append(entry);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file;
    }

    /** Writes a ledger file with no extra metadata. */
    public static File write(File file, List<GenericRecord> entries, CodecFactory codec, int syncInterval) {
        return write(file, entries, codec, syncInterval, Map.of());
    }

    /** Reads every entry's ID, in file order. */
    public static List<Long> readIds(File file) {
        List<Long> ids = new ArrayList<>();
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            for (GenericRecord entry : reader) {
                ids.add((Long) entry.get("entryId"));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ids;
    }

    /** Reads one header entry, such as {@code avro.codec}. */
    public static String metadata(File file, String key) {
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            return reader.getMetaString(key);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Schema load(String resource) {
        try (InputStream in = Ledger.class.getResourceAsStream(resource)) {
            return new SchemaParser().parse(in).mainSchema();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        }
    }
}
