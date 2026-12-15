package com.javanibble.module_02.section_02;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.2 – nested records.
 * <p>
 * A record is an ordered list of fields, and a field's type can itself be a
 * record. Here an {@code Account} holds an {@code AccountHolder}, which holds an
 * {@code Address}. Each nested value is a {@link GenericRecord} built with the
 * nested schema, which you get from the parent field.
 * <p>
 * In binary, nesting leaves no trace: there are no markers for where a nested
 * record starts or ends. The encoder simply writes every field in declaration
 * order, depth first, so an account is its account number followed by the
 * bytes of its holder.
 */
public final class AccountHolderRecords {

    public static final String RESOURCE = "/schemas/account-holder.avsc";

    private final Schema accountSchema = Schemas.load(RESOURCE);
    private final Schema holderSchema = accountSchema.getField("holder").schema();
    private final Schema addressSchema = holderSchema.getField("address").schema();

    public GenericRecord create(String accountNumber, String fullName,
                                String street, String city, String postalCode, String countryCode) {
        GenericRecord address = new GenericData.Record(addressSchema);
        address.put("street", street);
        address.put("city", city);
        address.put("postalCode", postalCode);
        address.put("countryCode", countryCode);

        GenericRecord holder = new GenericData.Record(holderSchema);
        holder.put("fullName", fullName);
        holder.put("address", address);

        GenericRecord account = new GenericData.Record(accountSchema);
        account.put("accountNumber", accountNumber);
        account.put("holder", holder);
        return account;
    }

    /** Navigates from the account, through the holder, to the city of the address. */
    public static String cityOf(GenericRecord account) {
        GenericRecord holder = (GenericRecord) account.get("holder");
        GenericRecord address = (GenericRecord) holder.get("address");
        return address.get("city").toString();
    }

    public byte[] encode(GenericRecord account) {
        return AvroBinary.encode(accountSchema, account);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(accountSchema, bytes);
    }

    public Schema accountSchema() {
        return accountSchema;
    }

    public Schema holderSchema() {
        return holderSchema;
    }

    public Schema addressSchema() {
        return addressSchema;
    }
}
