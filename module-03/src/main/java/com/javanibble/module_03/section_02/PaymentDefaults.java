package com.javanibble.module_03.section_02;

import com.javanibble.module_03.support.AvroBinary;
import com.javanibble.module_03.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.GenericRecordBuilder;

/**
 * Module 3.2 – defaults and record builders.
 * <p>
 * A default in a schema is not used when you write. The writer always writes
 * every field, and it fails if a non-null field has no value. Defaults are used
 * in two other places:
 * <ul>
 *   <li>{@link GenericRecordBuilder} fills in every field you did not set, when
 *       you call {@code build()};</li>
 *   <li>a reader fills in fields that the writer's schema did not have, during
 *       schema resolution.</li>
 * </ul>
 * A plain {@link GenericData.Record} does neither: an unset field is {@code null}.
 * <p>
 * The current schema, {@code card-payment.avsc}, has four fields with defaults:
 * {@code channel}, {@code installments}, {@code threeDSecure} and
 * {@code reference}. Version 1, {@code card-payment-v1.avsc}, has none of them.
 */
public final class PaymentDefaults {

    public static final String CURRENT = "/schemas/card-payment.avsc";
    public static final String VERSION_1 = "/schemas/card-payment-v1.avsc";

    private final Schema currentSchema = Schemas.load(CURRENT);
    private final Schema version1Schema = Schemas.load(VERSION_1);

    /** Sets only the fields without defaults, and lets the builder fill in the rest. */
    public GenericRecord build(String paymentId, String cardToken, long amountInCents, String currency,
                               String merchantId, String merchantName, int categoryCode) {
        return requiredFields(currentSchema,
            paymentId, cardToken, amountInCents, currency, merchantId, merchantName, categoryCode).build();
    }

    /** Sets the same fields on a plain record. The fields with defaults stay {@code null}. */
    public GenericRecord buildPlain(String paymentId, String cardToken, long amountInCents, String currency,
                                    String merchantId, String merchantName, int categoryCode) {
        GenericRecord payment = new GenericData.Record(currentSchema);
        payment.put("paymentId", paymentId);
        payment.put("cardToken", cardToken);
        payment.put("amountInCents", amountInCents);
        payment.put("currency", new GenericData.EnumSymbol(currentSchema.getField("currency").schema(), currency));
        payment.put("merchant", merchant(currentSchema, merchantId, merchantName, categoryCode));
        return payment;
    }

    /** Builds a payment with the version 1 schema, as an older service would. */
    public GenericRecord buildVersion1(String paymentId, String cardToken, long amountInCents, String currency,
                                       String merchantId, String merchantName, int categoryCode) {
        return requiredFields(version1Schema,
            paymentId, cardToken, amountInCents, currency, merchantId, merchantName, categoryCode).build();
    }

    /** Encodes a payment with its own schema. */
    public byte[] encode(GenericRecord payment) {
        return AvroBinary.encode(payment.getSchema(), payment);
    }

    /**
     * Reads bytes written with an older schema as a current payment. The reader
     * takes each missing field's value from its default.
     */
    public GenericRecord readAsCurrent(byte[] bytes, Schema writerSchema) {
        return AvroBinary.decode(writerSchema, currentSchema, bytes);
    }

    /** The default of a field, converted to the value a record would hold, such as an {@code EnumSymbol}. */
    public Object defaultOf(String fieldName) {
        return GenericData.get().getDefaultValue(currentSchema.getField(fieldName));
    }

    public Schema currentSchema() {
        return currentSchema;
    }

    public Schema version1Schema() {
        return version1Schema;
    }

    private static GenericRecordBuilder requiredFields(Schema schema,
                                                       String paymentId, String cardToken, long amountInCents,
                                                       String currency, String merchantId, String merchantName,
                                                       int categoryCode) {
        return new GenericRecordBuilder(schema)
            .set("paymentId", paymentId)
            .set("cardToken", cardToken)
            .set("amountInCents", amountInCents)
            .set("currency", new GenericData.EnumSymbol(schema.getField("currency").schema(), currency))
            .set("merchant", merchant(schema, merchantId, merchantName, categoryCode));
    }

    private static GenericRecord merchant(Schema paymentSchema, String merchantId, String name, int categoryCode) {
        return new GenericRecordBuilder(paymentSchema.getField("merchant").schema())
            .set("merchantId", merchantId)
            .set("name", name)
            .set("categoryCode", categoryCode)
            .build();
    }
}
