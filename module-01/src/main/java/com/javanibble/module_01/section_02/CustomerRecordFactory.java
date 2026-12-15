package com.javanibble.module_01.section_02;

import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 1.2 – your first record.
 * <p>
 * Generic records need no generated classes. A {@link GenericRecord} works like
 * a map whose keys are limited to the fields of its schema: you {@code put} and
 * {@code get} values by field name or by position. Setting a field the schema
 * does not declare throws {@link org.apache.avro.AvroRuntimeException}.
 * <p>
 * A {@link GenericData.Record} does not check the type of a value when you put
 * it, and does not fill in defaults. Section 1.3 shows where a wrong or missing
 * value is caught, and Module 3 covers defaults and validation.
 */
public final class CustomerRecordFactory {

    private final Schema schema;

    public CustomerRecordFactory(Schema schema) {
        this.schema = Objects.requireNonNull(schema, "schema");
    }

    /**
     * Creates a customer profile record.
     *
     * @param preferredName may be {@code null}, because the schema declares it as {@code ["null", "string"]}
     */
    public GenericRecord create(String customerId, String fullName, String email,
                                String preferredName, int yearOfBirth, boolean marketingConsent) {
        GenericRecord customer = new GenericData.Record(schema);
        customer.put("customerId", customerId);
        customer.put("fullName", fullName);
        customer.put("email", email);
        customer.put("preferredName", preferredName);
        customer.put("yearOfBirth", yearOfBirth);
        customer.put("marketingConsent", marketingConsent);
        return customer;
    }

    public Schema schema() {
        return schema;
    }
}
