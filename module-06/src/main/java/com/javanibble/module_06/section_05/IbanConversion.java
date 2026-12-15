package com.javanibble.module_06.section_05;

import com.javanibble.transactions.Iban;

import org.apache.avro.Conversion;
import org.apache.avro.LogicalType;
import org.apache.avro.Schema;

/**
 * Converts between an Avro {@code string} with the {@code iban} logical type
 * and an {@link Iban}. Reading a string that is not a valid IBAN throws
 * {@link IllegalArgumentException}.
 * <p>
 * Added to a {@code GenericData} model at runtime (Section 6.5), and named in
 * the plugin's {@code customConversions} at build time (Section 6.6), which is
 * why it needs a public no-argument constructor.
 */
public class IbanConversion extends Conversion<Iban> {

    @Override
    public Class<Iban> getConvertedType() {
        return Iban.class;
    }

    @Override
    public String getLogicalTypeName() {
        return IbanLogicalType.NAME;
    }

    @Override
    public Iban fromCharSequence(CharSequence value, Schema schema, LogicalType type) {
        return Iban.parse(value);
    }

    @Override
    public CharSequence toCharSequence(Iban value, Schema schema, LogicalType type) {
        return value.value();
    }

    @Override
    public Schema getRecommendedSchema() {
        return IbanLogicalType.get().addToSchema(Schema.create(Schema.Type.STRING));
    }
}
