package com.javanibble.module_03.section_05;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.javanibble.module_03.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;

/**
 * Module 3.5 – multi-file schemas.
 * <p>
 * One parser shares types between files. {@code money.avsc} defines
 * {@code com.javanibble.common.Money}, and both {@code payment.avsc} and
 * {@code refund.avsc} refer to it by name. Parsed with a single
 * {@link SchemaParser}, the three files share one definition of {@code Money}.
 * <p>
 * Order does not matter. A reference to a type the parser has not seen yet
 * stays unresolved until you ask for the schema, so this loader parses every
 * file first and only then calls {@code mainSchema()}. Parsing
 * {@code payment.avsc} on its own fails with
 * {@code Undefined schema: com.javanibble.common.Money}.
 * <p>
 * A resolved schema prints with every type it uses included, so
 * {@code payment.toString()} is a complete, self-contained schema again.
 */
public final class PaymentSchemaLoader {

    public static final String MONEY = "/schemas/multi-file/money.avsc";
    public static final String PAYMENT = "/schemas/multi-file/payment.avsc";
    public static final String REFUND = "/schemas/multi-file/refund.avsc";

    private PaymentSchemaLoader() {
    }

    /**
     * Parses the files with one parser, in the order given, and returns the main
     * schema of each file by full name.
     */
    public static Map<String, Schema> load(String... resources) {
        SchemaParser parser = new SchemaParser();
        List<SchemaParser.ParseResult> results = new ArrayList<>();
        for (String resource : resources) {
            results.add(Schemas.parse(parser, resource));
        }

        // Only now, with every file parsed, are the references resolved.
        Map<String, Schema> schemas = new LinkedHashMap<>();
        for (SchemaParser.ParseResult result : results) {
            Schema schema = result.mainSchema();
            schemas.put(schema.getFullName(), schema);
        }
        return schemas;
    }

    /** Parses a single file with its own parser, which only works if the file is self-contained. */
    public static Schema loadAlone(String resource) {
        return Schemas.load(resource);
    }
}
