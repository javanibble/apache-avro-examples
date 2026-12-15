package com.javanibble.module_06.section_02;

import java.math.BigDecimal;
import java.nio.ByteBuffer;

import com.javanibble.module_06.support.AvroBinary;
import com.javanibble.module_06.support.Schemas;

import org.apache.avro.Conversions;
import org.apache.avro.LogicalTypes;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 6.2 – decimals and money.
 * <p>
 * Never store money as {@code double}. A {@code double} holds a binary
 * fraction, so most decimal amounts, such as 0.10, are stored as the nearest
 * value it can hold, and sums drift: {@code 0.1 + 0.2} is not {@code 0.3}.
 * <p>
 * The {@code decimal} logical type keeps exact digits. Its schema fixes:
 * <ul>
 *   <li>{@code precision}, the most digits a value may have, here 12;</li>
 *   <li>{@code scale}, how many of them come after the decimal point, here 2.</li>
 * </ul>
 * The bytes hold the unscaled value as a two's-complement integer: 1234.50 is
 * written as 123450. {@link Conversions.DecimalConversion} converts a
 * {@link BigDecimal} to and from those bytes. It pads a smaller scale (1234.5
 * becomes 1234.50), but rejects an amount that would need rounding, such as
 * 1234.505, and one with too many digits. Rounding money is a business
 * decision, so the conversion leaves it to you.
 */
public final class MoneyCodec {

    public static final String RESOURCE = "/schemas/transaction-amount.avsc";

    private final Schema schema = Schemas.load(RESOURCE);
    private final GenericData model = new GenericData();

    public MoneyCodec() {
        model.addLogicalTypeConversion(new Conversions.DecimalConversion());
    }

    /**
     * Encodes an amount.
     *
     * @throws org.apache.avro.AvroTypeException if the amount needs rounding or has too many digits
     */
    public byte[] encode(BigDecimal amount, String currency) {
        GenericRecord record = new GenericData.Record(schema);
        record.put("amount", amount);
        record.put("currency", currency);
        return AvroBinary.encode(schema, model, record);
    }

    /** Decodes an amount. It always has the schema's scale, 2. */
    public BigDecimal decodeAmount(byte[] bytes) {
        GenericRecord record = AvroBinary.decode(schema, model, bytes);
        return (BigDecimal) record.get("amount");
    }

    /** Reads the amount without the conversion: the raw two's-complement bytes. */
    public ByteBuffer decodeRaw(byte[] bytes) {
        GenericRecord record = AvroBinary.decode(schema, GenericData.get(), bytes);
        return (ByteBuffer) record.get("amount");
    }

    public LogicalTypes.Decimal decimalType() {
        return (LogicalTypes.Decimal) schema.getField("amount").schema().getLogicalType();
    }
}
