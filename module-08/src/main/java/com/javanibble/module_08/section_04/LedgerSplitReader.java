package com.javanibble.module_08.section_04;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.apache.avro.file.DataFileReader;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 8.4 – seeking and splitting.
 * <p>
 * Sync markers allow parallel reads. Cut the file into byte ranges, called
 * splits, without looking at its contents. Each worker then:
 * <ol>
 *   <li>calls {@link DataFileReader#sync(long) sync(start)}, which moves to the
 *       first block that starts after {@code start}, by searching for the next
 *       sync marker;</li>
 *   <li>reads records while {@link DataFileReader#pastSync(long) pastSync(end)}
 *       is {@code false}, that is, until the current block started at or after
 *       {@code end}.</li>
 * </ol>
 * A block belongs to the split in which its preceding sync marker ends, so
 * every block, and every record, is read by exactly one worker. Hadoop and
 * Spark read Avro files this way.
 */
public final class LedgerSplitReader {

    /** A byte range of a file: {@code start} inclusive, {@code end} exclusive. */
    public record Split(long start, long end) {
    }

    /** Cuts a file of {@code fileLength} bytes into {@code count} splits of about equal size. */
    public static List<Split> splits(long fileLength, int count) {
        return IntStream.range(0, count)
            .mapToObj(i -> new Split(fileLength * i / count, fileLength * (i + 1) / count))
            .toList();
    }

    /** Reads the IDs of the entries in the blocks that belong to one split. */
    public List<Long> readSplit(File file, Split split) {
        List<Long> ids = new ArrayList<>();
        try (DataFileReader<GenericRecord> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            reader.sync(split.start());
            while (reader.hasNext() && !reader.pastSync(split.end())) {
                ids.add((Long) reader.next().get("entryId"));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ids;
    }

    /** Reads the whole file with one worker per split, each with its own reader, and returns each split's IDs. */
    public List<List<Long>> readInParallel(File file, int workers) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<List<Long>>> results = splits(file.length(), workers).stream()
                .map(split -> executor.submit(() -> readSplit(file, split)))
                .toList();
            return results.stream().map(LedgerSplitReader::join).toList();
        }
    }

    private static List<Long> join(Future<List<Long>> result) {
        try {
            return result.get();
        } catch (Exception e) {
            throw new IllegalStateException("A split failed", e);
        }
    }
}
