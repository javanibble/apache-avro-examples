package com.javanibble.module_04.section_04;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.avro.Schema;
import org.apache.avro.idl.IdlFile;
import org.apache.avro.idl.IdlReader;

/**
 * Module 4.4 – Avro IDL.
 * <p>
 * IDL is a shorter way to write schemas. An {@code .avdl} file looks like Java:
 * {@code record PaymentStatusReport { string reportId; ... }}. It has comments,
 * {@code /** doc comments *}{@code /} that become {@code doc}, shorthand such as
 * {@code string?} for {@code ["null", "string"]}, and {@code import} to reuse
 * types from other files, including {@code .avsc} files.
 * <p>
 * There are two ways to use it:
 * <ul>
 *   <li>at build time, the plugin's {@code idl} goal generates Java classes,
 *       here {@code PaymentStatusReport} and {@code PaymentStatus};</li>
 *   <li>at runtime, {@link IdlReader} parses the file into a {@link Schema},
 *       which is what this class does.</li>
 * </ul>
 * The module POM copies {@code src/main/avro} to {@code avro/} on the classpath,
 * so both ways read the same file. Imports are resolved relative to the file
 * that contains them, so the IDL must be read from a location, not from a bare
 * stream, when it imports anything.
 */
public final class PaymentIdlLoader {

    public static final String STATUS_REPORT_IDL = "/avro/payment-status.avdl";

    private PaymentIdlLoader() {
    }

    /** Parses an IDL file on the classpath, resolving its imports relative to it. */
    public static IdlFile load(String resource) {
        URL url = PaymentIdlLoader.class.getResource(resource);
        if (url == null) {
            throw new IllegalStateException("IDL not found on the classpath: " + resource);
        }
        try (InputStream in = url.openStream()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return new IdlReader().parse(url.toURI(), text);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource, e);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The main schema declared by {@code schema PaymentStatusReport;}. */
    public static Schema statusReportSchema() {
        return load(STATUS_REPORT_IDL).getMainSchema();
    }

    /** Every named type the IDL file can see, including the imported ones, by full name. */
    public static Map<String, Schema> namedSchemas() {
        return load(STATUS_REPORT_IDL).getNamedSchemas();
    }

    /** Parses IDL text that does not import anything. */
    public static IdlFile parse(String idl) {
        try {
            return new IdlReader().parse(new ByteArrayInputStream(idl.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
