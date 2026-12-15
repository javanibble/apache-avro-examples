package com.javanibble.module_06.section_05;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import com.javanibble.transactions.Iban;

import org.apache.avro.LogicalType;
import org.apache.avro.LogicalTypes;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.DecoderFactory;
import org.apache.avro.io.EncoderFactory;

/**
 * Module 6.5 – custom logical types.
 * <p>
 * You can add domain types. A custom logical type needs three pieces:
 * <ol>
 *   <li>this class, a {@link LogicalType} named {@code iban} that checks it is
 *       only placed on a {@code string};</li>
 *   <li>{@link IbanLogicalTypeFactory}, registered with {@link LogicalTypes#register},
 *       so the parser turns {@code "logicalType": "iban"} into this type;</li>
 *   <li>{@link IbanConversion}, added to a data model, which converts between
 *       the {@code string} in the bytes and an {@link Iban} object in Java.</li>
 * </ol>
 * The bytes stay an ordinary Avro string, so a reader that knows nothing of
 * IBANs still reads the text. A reader with the conversion gets a validated
 * {@code Iban}: a string that is not a valid IBAN fails when it is read.
 * <p>
 * Registration is global and must happen before a schema that uses the type is
 * parsed. A schema parsed earlier keeps {@code "logicalType": "iban"} only as an
 * unknown property, and the conversion is never applied to it.
 */
public class IbanLogicalType extends LogicalType {

    public static final String NAME = "iban";

    private static final IbanLogicalType INSTANCE = new IbanLogicalType();

    private IbanLogicalType() {
        super(NAME);
    }

    public static IbanLogicalType get() {
        return INSTANCE;
    }

    /** Registers the logical type with the parser. Safe to call more than once. */
    public static void register() {
        LogicalTypes.register(new IbanLogicalTypeFactory());
    }

    @Override
    public void validate(Schema schema) {
        super.validate(schema);
        if (schema.getType() != Schema.Type.STRING) {
            throw new IllegalArgumentException("Logical type iban must be backed by a string, not " + schema.getType());
        }
    }

    /** A generic data model that converts {@code iban} strings to {@link Iban} objects and back. */
    public static GenericData model() {
        GenericData model = new GenericData();
        model.addLogicalTypeConversion(new IbanConversion());
        return model;
    }

    /** Encodes a record using a data model with the IBAN conversion. */
    public static byte[] encode(Schema schema, GenericRecord record) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        try {
            new GenericDatumWriter<GenericRecord>(schema, model()).write(record, encoder);
            encoder.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** Decodes a record using a data model with the IBAN conversion. */
    public static GenericRecord decode(Schema schema, byte[] bytes) {
        try {
            return new GenericDatumReader<GenericRecord>(schema, schema, model())
                .read(null, DecoderFactory.get().binaryDecoder(bytes, null));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
