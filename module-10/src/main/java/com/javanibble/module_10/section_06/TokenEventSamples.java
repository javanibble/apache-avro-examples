package com.javanibble.module_10.section_06;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.specific.SpecificDatumReader;
import org.apache.avro.util.RandomData;

/**
 * Module 10.6 – regression tests.
 * <p>
 * Old files are your best tests. Data written years ago with an old schema
 * must still be readable after every change, and a compatibility check (Module
 * 7.6) only compares schemas. So keep one sample file for each schema version,
 * never change it, and read every sample with the current code in every build.
 * <p>
 * {@link RandomData} fills a sample with random values that still follow the
 * schema: random branches of unions, empty and full arrays, every enum symbol,
 * timestamps millions of years from 1970. With a fixed seed it produces the
 * same records every time, so the samples are repeatable and a test can check
 * that a sample still holds exactly what was generated.
 * <p>
 * When the schema changes, add an entry to {@link #SAMPLES} and run
 * {@link #main(String[])}, which writes only the samples that don't exist yet.
 */
public final class TokenEventSamples {

    /** One sample file: the schema version it was written with, and how it was generated. */
    public record Sample(String fileName, Schema schema, int count, long seed) {
    }

    public static final Schema V1 = TokenEvents.load("/schemas/token-event-v1.avsc");

    /** Every sample, oldest first. Never change or remove an entry. */
    public static final List<Sample> SAMPLES = List.of(
        new Sample("token-event-v1.avro", V1, 25, 1L),
        new Sample("token-event-v2.avro", TokenEvent.getClassSchema(), 25, 2L));

    /** The records a sample holds, generated again from its seed. */
    public static List<Object> generate(Sample sample) {
        List<Object> records = new ArrayList<>();
        new RandomData(GenericData.get(), sample.schema(), sample.count(), sample.seed()).forEach(records::add);
        return records;
    }

    /** Writes a sample file. */
    public static void write(Sample sample, File file) {
        try (DataFileWriter<Object> writer = new DataFileWriter<>(new GenericDatumWriter<>(sample.schema()))) {
            writer.create(sample.schema(), file);
            for (Object record : generate(sample)) {
                writer.append(record);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads a sample with the current code: the writer's schema from the file, the generated class as the reader. */
    public List<TokenEvent> read(File sample) {
        List<TokenEvent> events = new ArrayList<>();
        try (DataFileReader<TokenEvent> reader = new DataFileReader<>(sample, new SpecificDatumReader<>(TokenEvent.class))) {
            reader.forEach(events::add);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return events;
    }

    /** Reads every {@code .avro} file in a directory, by file name. */
    public Map<String, List<TokenEvent>> readAll(Path directory) {
        Map<String, List<TokenEvent>> events = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(file -> file.toString().endsWith(".avro")).sorted()
                .forEach(file -> events.put(file.getFileName().toString(), read(file.toFile())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return events;
    }

    /**
     * Writes each sample in {@link #SAMPLES} that the directory doesn't have yet.
     * Existing samples are never overwritten.
     *
     * @param args the sample directory, normally {@code module-10/src/test/resources/samples}
     */
    public static void main(String[] args) throws IOException {
        Path directory = Path.of(args[0]);
        Files.createDirectories(directory);
        for (Sample sample : SAMPLES) {
            Path file = directory.resolve(sample.fileName());
            if (Files.notExists(file)) {
                write(sample, file.toFile());
                System.out.println("Wrote " + file);
            }
        }
    }
}
