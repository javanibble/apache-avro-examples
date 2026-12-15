package com.javanibble.module_03.section_04;

import java.util.Optional;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.NameValidator;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;

/**
 * Module 3.4 – invalid schemas.
 * <p>
 * Bad schemas fail at parse time, long before any data is written. The parser
 * reports two families of problems:
 * <ul>
 *   <li>{@link org.apache.avro.SchemaParseException} for structure and names:
 *       an illegal character in a name, a missing {@code type} or {@code name},
 *       or text that is not JSON;</li>
 *   <li>{@link org.apache.avro.AvroTypeException} for values that do not fit
 *       their type, such as the default {@code "100"} for a {@code long}.</li>
 * </ul>
 * Both extend {@link AvroRuntimeException}, which {@link #problemWith(String)} catches.
 * <p>
 * Not every mistake is caught by the parser. A field default naming a symbol
 * that its enum does not have is only noticed when the default is first used.
 * {@link #checkDefaults(Schema)} forces that check, so the problem shows up in
 * the build rather than in production.
 * <p>
 * By default, names may use any Unicode letter. Other Avro implementations
 * only accept ASCII letters, digits and underscores; {@link #parsePortable(String)}
 * enforces that stricter rule.
 */
public final class PaymentSchemaRules {

    private PaymentSchemaRules() {
    }

    /** Parses a schema with the default rules and checks every field default. */
    public static Schema parse(String schemaJson) {
        Schema schema = SchemaParser.parseSingle(schemaJson);
        checkDefaults(schema);
        return schema;
    }

    /** Parses a schema, allowing only ASCII names that every Avro implementation accepts. */
    public static Schema parsePortable(String schemaJson) {
        Schema schema = new SchemaParser(NameValidator.STRICT_VALIDATOR).parse(schemaJson).mainSchema();
        checkDefaults(schema);
        return schema;
    }

    /** Returns the reason a schema is invalid, or empty if it is fine. */
    public static Optional<String> problemWith(String schemaJson) {
        try {
            parse(schemaJson);
            return Optional.empty();
        } catch (AvroRuntimeException e) {
            return Optional.of(e.getMessage());
        }
    }

    /**
     * Converts the default of every field, in every nested record, to the value a
     * record would hold. A default that cannot be converted throws
     * {@link org.apache.avro.AvroTypeException}.
     */
    public static void checkDefaults(Schema schema) {
        switch (schema.getType()) {
            case RECORD -> {
                for (Schema.Field field : schema.getFields()) {
                    if (field.hasDefaultValue()) {
                        GenericData.get().getDefaultValue(field);
                    }
                    checkDefaults(field.schema());
                }
            }
            case UNION -> schema.getTypes().forEach(PaymentSchemaRules::checkDefaults);
            case ARRAY -> checkDefaults(schema.getElementType());
            case MAP -> checkDefaults(schema.getValueType());
            default -> {
                // Primitives, enums and fixed types contain no fields.
            }
        }
    }
}
