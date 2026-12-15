package com.javanibble.module_02.section_01;

import java.nio.ByteBuffer;
import java.util.Objects;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.1 – primitive types.
 * <p>
 * Avro has eight primitive types. When a generic reader decodes them, each
 * becomes this Java type:
 * <table>
 *   <caption>Primitive types and their generic Java types</caption>
 *   <tr><th>Avro</th><th>Java</th><th>Binary encoding</th></tr>
 *   <tr><td>{@code null}</td><td>{@code null}</td><td>zero bytes</td></tr>
 *   <tr><td>{@code boolean}</td><td>{@code Boolean}</td><td>one byte</td></tr>
 *   <tr><td>{@code int}</td><td>{@code Integer}</td><td>zig-zag varint, 1 to 5 bytes</td></tr>
 *   <tr><td>{@code long}</td><td>{@code Long}</td><td>zig-zag varint, 1 to 10 bytes</td></tr>
 *   <tr><td>{@code float}</td><td>{@code Float}</td><td>4 bytes</td></tr>
 *   <tr><td>{@code double}</td><td>{@code Double}</td><td>8 bytes</td></tr>
 *   <tr><td>{@code bytes}</td><td>{@code ByteBuffer}</td><td>length, then the bytes</td></tr>
 *   <tr><td>{@code string}</td><td>{@code org.apache.avro.util.Utf8}</td><td>length, then UTF-8 bytes</td></tr>
 * </table>
 * <p>
 * The last row is the trap: a decoded string is a {@code Utf8}, which is never
 * {@code equals} to a {@code String}. Call {@code toString()} before comparing,
 * as {@link #accountNumberOf(GenericRecord)} does.
 */
public final class AccountPrimitives {

    public static final String RESOURCE = "/schemas/bank-account.avsc";

    private final Schema schema = Schemas.load(RESOURCE);

    public Schema schema() {
        return schema;
    }

    public GenericRecord create(String accountNumber, boolean overdraftAllowed, int branchCode,
                                long openedAtEpochMillis, float interestRate, double balance,
                                byte[] signatureImage) {
        GenericRecord account = new GenericData.Record(schema);
        account.put("accountNumber", accountNumber);
        account.put("overdraftAllowed", overdraftAllowed);
        account.put("branchCode", branchCode);
        account.put("openedAtEpochMillis", openedAtEpochMillis);
        account.put("interestRate", interestRate);
        account.put("balance", balance);
        account.put("signatureImage", ByteBuffer.wrap(signatureImage));
        account.put("legacyReference", null);
        return account;
    }

    public byte[] encode(GenericRecord account) {
        return AvroBinary.encode(schema, account);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(schema, bytes);
    }

    /** Reads the account number as a {@code String}, whether the record holds a {@code String} or a {@code Utf8}. */
    public static String accountNumberOf(GenericRecord account) {
        return Objects.toString(account.get("accountNumber"), null);
    }
}
