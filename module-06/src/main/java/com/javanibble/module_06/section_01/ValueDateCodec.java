package com.javanibble.module_06.section_01;

import java.time.LocalDate;

import com.javanibble.module_06.support.AvroBinary;
import com.javanibble.module_06.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.data.TimeConversions;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 6.1 – what a logical type is.
 * <p>
 * A logical type adds meaning to a basic type. In {@code value-date.avsc} the
 * value date is
 * <pre>{"type": "int", "logicalType": "date"}</pre>
 * The bytes hold an ordinary {@code int}: the number of days since 1970-01-01.
 * The logical type tells a reader that the number means a calendar date.
 * <p>
 * What a reader does with it depends on its data model. A model with
 * {@link TimeConversions.DateConversion} turns the {@code int} into a
 * {@link LocalDate}, and back when writing. A model without it, such as
 * {@code GenericData.get()}, or a reader whose schema has no logical type,
 * still reads the plain {@code int}. Nothing breaks; the reader just sees less.
 * <p>
 * An invalid logical type, such as {@code date} on a {@code string}, is
 * silently ignored, and the field is treated as its base type.
 */
public final class ValueDateCodec {

    public static final String RESOURCE = "/schemas/value-date.avsc";

    private final Schema schema = Schemas.load(RESOURCE);
    private final GenericData withConversion = new GenericData();

    public ValueDateCodec() {
        withConversion.addLogicalTypeConversion(new TimeConversions.DateConversion());
    }

    /** Writes the value date from a {@link LocalDate}; the conversion turns it into days. */
    public byte[] encode(String transactionId, LocalDate valueDate) {
        GenericRecord entry = new GenericData.Record(schema);
        entry.put("transactionId", transactionId);
        entry.put("valueDate", valueDate);
        return AvroBinary.encode(schema, withConversion, entry);
    }

    /** Reads the value date as a {@link LocalDate}. */
    public LocalDate decodeValueDate(byte[] bytes) {
        GenericRecord entry = AvroBinary.decode(schema, withConversion, bytes);
        return (LocalDate) entry.get("valueDate");
    }

    /** Reads the same bytes with a model that has no conversions: the value date is an {@code Integer}. */
    public Object decodeRaw(byte[] bytes) {
        GenericRecord entry = AvroBinary.decode(schema, GenericData.get(), bytes);
        return entry.get("valueDate");
    }

    public Schema schema() {
        return schema;
    }
}
