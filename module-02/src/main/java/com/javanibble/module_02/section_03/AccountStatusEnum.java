package com.javanibble.module_02.section_03;

import java.util.List;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.3 – enums.
 * <p>
 * An enum lists its symbols, and a value is written as the symbol's position
 * in that list, not as its name. {@code ACTIVE} is the second symbol, so it is
 * written as the index 1 (a single byte, {@code 02}, in zig-zag form).
 * <p>
 * That makes symbol order part of the binary format. Moving a symbol changes
 * what existing bytes mean. Add new symbols at the end, and see Module 7.5 for
 * how a reader copes with symbols it does not know.
 * <p>
 * In the generic model an enum value is a {@link GenericData.EnumSymbol}, not
 * a {@code String} and not a Java {@code enum}.
 */
public final class AccountStatusEnum {

    public static final String RESOURCE = "/schemas/account-status.avsc";

    private final Schema changeSchema = Schemas.load(RESOURCE);
    private final Schema statusSchema = changeSchema.getField("status").schema();

    /**
     * Creates a status change. The symbol is not checked here; an unknown
     * symbol fails when the record is written.
     */
    public GenericRecord create(String accountNumber, String status) {
        GenericRecord change = new GenericData.Record(changeSchema);
        change.put("accountNumber", accountNumber);
        change.put("status", new GenericData.EnumSymbol(statusSchema, status));
        return change;
    }

    public List<String> symbols() {
        return statusSchema.getEnumSymbols();
    }

    /** The position that is written to the bytes for this symbol. */
    public int indexOf(String symbol) {
        return statusSchema.getEnumOrdinal(symbol);
    }

    public byte[] encode(GenericRecord change) {
        return AvroBinary.encode(changeSchema, change);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(changeSchema, bytes);
    }

    public Schema changeSchema() {
        return changeSchema;
    }

    public Schema statusSchema() {
        return statusSchema;
    }
}
