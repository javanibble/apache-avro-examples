package com.javanibble.module_10.section_06;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.javanibble.module_10.section_06.TokenEventSamples.Sample;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;
import org.apache.avro.SchemaNormalization;
import org.apache.avro.file.DataFileReader;
import org.apache.avro.generic.GenericDatumReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

/**
 * Module 10.6 – old files are your best tests.
 */
class TokenEventSamplesTest {

    static final List<Sample> SAMPLES = TokenEventSamples.SAMPLES;
    private static Path samples;

    private final TokenEventSamples sampleReader = new TokenEventSamples();

    @BeforeAll
    static void findSamples() throws URISyntaxException {
        samples = Path.of(TokenEventSamplesTest.class.getResource("/samples").toURI());
    }

    private static Schema writerSchemaOf(File file) throws IOException {
        try (DataFileReader<Object> reader = new DataFileReader<>(file, new GenericDatumReader<>())) {
            return reader.getSchema();
        }
    }

    @Test
    void everySampleReadsWithTheCurrentCode() {
        Map<String, List<TokenEvent>> events = sampleReader.readAll(samples);

        assertEquals(List.of("token-event-v1.avro", "token-event-v2.avro"), List.copyOf(events.keySet()));
        events.values().forEach(list -> assertEquals(25, list.size()));
    }

    @Test
    void oldSamplesGetTheNewDefaults() {
        List<TokenEvent> v1 = sampleReader.read(samples.resolve("token-event-v1.avro").toFile());

        assertTrue(v1.stream().allMatch(event -> event.getIpAddress() == null));
        assertTrue(v1.stream().allMatch(event -> event.getAttributes().isEmpty()));
    }

    @ParameterizedTest(name = "{0}")
    @FieldSource("SAMPLES")
    void sampleStillHoldsWhatWasGenerated(Sample sample) throws IOException {
        // Regenerate from the seed and compare: the file is unchanged and still decodes the same way.
        List<Object> stored = new ArrayList<>();
        try (DataFileReader<Object> reader = new DataFileReader<>(samples.resolve(sample.fileName()).toFile(),
                new GenericDatumReader<>())) {
            reader.forEach(stored::add);
        }

        assertEquals(TokenEventSamples.generate(sample), stored);
    }

    @ParameterizedTest(name = "{0}")
    @FieldSource("SAMPLES")
    void sampleWasWrittenWithItsSchema(Sample sample) throws IOException {
        Schema written = writerSchemaOf(samples.resolve(sample.fileName()).toFile());

        assertEquals(SchemaNormalization.toParsingForm(sample.schema()), SchemaNormalization.toParsingForm(written));
    }

    @Test
    void currentSchemaHasASample() {
        // Fails as soon as the schema changes without a new sample: add one to SAMPLES and run main.
        String current = SchemaNormalization.toParsingForm(TokenEvent.getClassSchema());

        assertTrue(SAMPLES.stream().anyMatch(sample -> SchemaNormalization.toParsingForm(sample.schema()).equals(current)));
    }

    @Test
    void everySampleFileIsListed() throws IOException {
        try (Stream<Path> files = Files.list(samples)) {
            List<String> onDisk = files.map(file -> file.getFileName().toString()).sorted().toList();

            assertEquals(SAMPLES.stream().map(Sample::fileName).sorted().toList(), onDisk);
        }
    }

    @Test
    void sameSeedGivesTheSameRecords() {
        Sample sample = SAMPLES.getFirst();

        assertEquals(TokenEventSamples.generate(sample), TokenEventSamples.generate(sample));
        assertNotEquals(TokenEventSamples.generate(sample),
            TokenEventSamples.generate(new Sample(sample.fileName(), sample.schema(), sample.count(), 99L)));
    }

    @Test
    void randomDataCoversEdgeCases() {
        List<TokenEvent> v2 = sampleReader.read(samples.resolve("token-event-v2.avro").toFile());

        assertTrue(v2.stream().anyMatch(event -> event.getIpAddress() == null), "null branch of the union");
        assertTrue(v2.stream().anyMatch(event -> event.getIpAddress() != null), "string branch of the union");
        assertTrue(v2.stream().anyMatch(event -> event.getIssuedAt().getEpochSecond() < 0), "before 1970");
    }

    @Test
    void mainNeverOverwritesASample(@TempDir Path directory) throws IOException {
        TokenEventSamples.main(new String[] {directory.toString()});
        Path v1 = directory.resolve("token-event-v1.avro");
        byte[] written = Files.readAllBytes(v1);

        TokenEventSamples.main(new String[] {directory.toString()});

        // Each write picks a new random sync marker, so equal bytes mean the file wasn't touched.
        assertArrayEquals(written, Files.readAllBytes(v1));
    }
}
