package com.javanibble.module_10.section_01;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

import com.javanibble.module_10.support.TokenEvents;
import com.javanibble.tokens.TokenEvent;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.IndexedRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.util.ClassSecurityValidator;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.Test;

/**
 * Module 10.1 – a schema can name a class to load.
 */
class TrustedClassPolicyTest {

    private final TrustedClassPolicy policy = new TrustedClassPolicy();

    /** A schema an attacker might put in a file header: one string field that names a class. */
    private static Schema schemaNaming(String className) {
        return SchemaParser.parseSingle("""
            {"type": "record", "name": "Report", "namespace": "org.example",
             "fields": [{"name": "value", "type": {"type": "string", "java-class": "%s"}}]}
            """.formatted(className));
    }

    private static byte[] data(Schema schema, String value) throws IOException {
        GenericRecord report = new GenericData.Record(schema);
        report.put("value", value);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new GenericDatumWriter<GenericRecord>(schema).write(report, encoder);
        encoder.flush();
        return out.toByteArray();
    }

    private Object valueRead(Schema schema, byte[] data) {
        return ((IndexedRecord) policy.readWithSchemaFromInput(schema, data)).get(0);
    }

    @Test
    void untrustedClassIsRefused() throws IOException {
        Schema hostile = schemaNaming("java.io.File");
        byte[] data = data(hostile, "/etc/passwd");

        SecurityException e = assertThrows(SecurityException.class, () -> valueRead(hostile, data));

        assertTrue(e.getMessage().startsWith("Forbidden java.io.File! This class is not trusted"));
    }

    @Test
    void trustingEverythingLetsTheSchemaChooseTheClass() throws Exception {
        Schema hostile = schemaNaming("java.io.File");
        byte[] data = data(hostile, "/etc/passwd");

        Object value = TrustedClassPolicy.withPolicy(TrustedClassPolicy.TRUST_EVERYTHING, () -> valueRead(hostile, data));

        assertEquals(new File("/etc/passwd"), value);
    }

    @Test
    void genericReaderNeverLoadsClasses() throws Exception {
        Schema hostile = schemaNaming("java.io.File");
        byte[] data = data(hostile, "/etc/passwd");

        GenericRecord report = new GenericDatumReader<GenericRecord>(hostile)
            .read(null, DecoderFactory.get().binaryDecoder(data, null));

        assertInstanceOf(Utf8.class, report.get("value"));
    }

    @Test
    void trustingAPackageTrustsEveryClassInIt() throws IOException {
        // The parent POM trusts com.javanibble, so this test class's gadget is trusted too.
        Schema gadget = schemaNaming(CountingGadget.class.getName());
        int before = CountingGadget.CREATED.get();

        Object value = valueRead(gadget, data(gadget, "anything"));

        assertInstanceOf(CountingGadget.class, value);
        assertEquals(before + 1, CountingGadget.CREATED.get());
    }

    @Test
    void listingExactClassesRefusesEverythingElse() throws IOException {
        Schema gadget = schemaNaming(CountingGadget.class.getName());
        byte[] data = data(gadget, "anything");
        int before = CountingGadget.CREATED.get();

        assertThrows(SecurityException.class,
            () -> TrustedClassPolicy.withPolicy(TrustedClassPolicy.tokenClassesOnly(), () -> valueRead(gadget, data)));
        assertEquals(before, CountingGadget.CREATED.get(), "refused before the constructor ran");
    }

    @Test
    void exactListStillReadsTheDomain() throws Exception {
        TokenEvent issued = TokenEvents.issued("E-1");

        TokenEvent read = TrustedClassPolicy.withPolicy(TrustedClassPolicy.tokenClassesOnly(),
            () -> policy.readTokenEvent(TokenEvents.encode(issued)));

        assertEquals(issued, read);
    }

    @Test
    void generatedEnumsNeedTrustToo() {
        // Trusting only the record class isn't enough: its enums are loaded by name as well.
        var recordOnly = ClassSecurityValidator.composite(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES,
            ClassSecurityValidator.builder().add(TokenEvent.class).build());
        byte[] data = TokenEvents.encode(TokenEvents.issued("E-1"));

        SecurityException e = assertThrows(SecurityException.class,
            () -> TrustedClassPolicy.withPolicy(recordOnly, () -> policy.readTokenEvent(data)));

        assertTrue(e.getMessage().startsWith("Forbidden com.javanibble.tokens.Token"), e.getMessage());
    }

    @Test
    void defaultsTrustOnlyBasicJavaTypes() {
        assertTrue(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES.isTrusted(String.class));
        assertTrue(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES.isTrusted(java.math.BigDecimal.class));
        assertFalse(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES.isTrusted(File.class));
        assertFalse(ClassSecurityValidator.DEFAULT_TRUSTED_CLASSES.isTrusted(TokenEvent.class));
    }

    @Test
    void policyIsRestoredAfterwards() throws Exception {
        var before = ClassSecurityValidator.getGlobal();

        TrustedClassPolicy.withPolicy(TrustedClassPolicy.TRUST_EVERYTHING, () -> null);

        assertEquals(before, ClassSecurityValidator.getGlobal());
    }
}
