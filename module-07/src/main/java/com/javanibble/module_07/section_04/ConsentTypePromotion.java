package com.javanibble.module_07.section_04;

import com.javanibble.module_07.support.AvroBinary;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.SchemaCompatibility;
import org.apache.avro.SchemaCompatibility.SchemaCompatibilityType;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 7.4 – type promotion.
 * <p>
 * A reader may ask for a wider type than the writer used. The allowed
 * promotions are:
 * <ul>
 *   <li>{@code int} to {@code long}, {@code float} or {@code double};</li>
 *   <li>{@code long} to {@code float} or {@code double};</li>
 *   <li>{@code float} to {@code double};</li>
 *   <li>{@code string} to {@code bytes}, and {@code bytes} to {@code string}.</li>
 * </ul>
 * Nothing narrows: a {@code long} can't be read as an {@code int}, even when
 * the value would fit. And "wider" doesn't always mean exact: a {@code float}
 * or {@code double} can't hold every {@code long}.
 * <p>
 * The schemas here are one-field records, built in code for each type pair,
 * around the consent's {@code maxPayments} limit.
 */
public final class ConsentTypePromotion {

    /** A record holding just the payment limit, with the given type. */
    public static Schema limitSchema(Schema.Type type) {
        return SchemaBuilder.record("ConsentLimit").namespace("com.javanibble.consent")
            .fields()
            .name("maxPayments").type(Schema.create(type)).noDefault()
            .endRecord();
    }

    /** Writes the value as {@code writerType} and reads it back as {@code readerType}. */
    public Object promote(Object value, Schema.Type writerType, Schema.Type readerType) {
        GenericRecord limit = new GenericData.Record(limitSchema(writerType));
        limit.put("maxPayments", value);
        return AvroBinary.readAs(limit, limitSchema(readerType)).get("maxPayments");
    }

    /** Whether a reader of {@code readerType} can read data written as {@code writerType}. */
    public static boolean canPromote(Schema.Type writerType, Schema.Type readerType) {
        return SchemaCompatibility.checkReaderWriterCompatibility(
                Schema.create(readerType), Schema.create(writerType))
            .getType() == SchemaCompatibilityType.COMPATIBLE;
    }
}
