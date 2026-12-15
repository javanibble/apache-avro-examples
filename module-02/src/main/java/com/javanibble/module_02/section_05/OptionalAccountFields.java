package com.javanibble.module_02.section_05;

import java.util.Optional;

import com.javanibble.module_02.support.AvroBinary;
import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 2.5 – unions and optional fields.
 * <p>
 * Every field is required unless its type is a union that allows {@code null}.
 * The usual optional field is {@code ["null", "string"]} with {@code "default": null}.
 * Avro 1.12 accepts a union default that matches any branch, but older versions
 * and other languages require it to match the <em>first</em> branch, so put
 * {@code "null"} first. A default that matches no branch fails at parse time.
 * <p>
 * In binary, a union value is the index of the chosen branch followed by the
 * value itself. A missing nickname is the single byte {@code 00}; the nickname
 * {@code "Rainy day"} is {@code 02} (branch 1), then the string.
 * <p>
 * Java has no union type, so the generic model stores the plain value and
 * works out the branch from its Java type when writing. A value that matches
 * no branch fails with {@link org.apache.avro.UnresolvedUnionException}.
 */
public final class OptionalAccountFields {

    public static final String RESOURCE = "/schemas/savings-account.avsc";

    private final Schema schema = Schemas.load(RESOURCE);
    private final Schema jointHolderSchema = schema.getField("jointHolder").schema().getTypes().get(1);

    /** Creates an open savings account with no nickname and no joint holder. */
    public GenericRecord create(String accountNumber) {
        GenericRecord account = new GenericData.Record(schema);
        account.put("accountNumber", accountNumber);
        account.put("nickname", null);
        account.put("closedOnEpochDay", null);
        account.put("jointHolder", null);
        return account;
    }

    public GenericRecord withNickname(GenericRecord account, String nickname) {
        account.put("nickname", nickname);
        return account;
    }

    public GenericRecord withJointHolder(GenericRecord account, String fullName) {
        GenericRecord jointHolder = new GenericData.Record(jointHolderSchema);
        jointHolder.put("fullName", fullName);
        account.put("jointHolder", jointHolder);
        return account;
    }

    /** Turns the optional field into an {@link Optional}, so callers never see {@code null} or {@code Utf8}. */
    public static Optional<String> nicknameOf(GenericRecord account) {
        return Optional.ofNullable(account.get("nickname")).map(Object::toString);
    }

    /** The union branch that would be written for the value currently in a field. */
    public int branchOf(GenericRecord account, String fieldName) {
        Schema union = schema.getField(fieldName).schema();
        return GenericData.get().resolveUnion(union, account.get(fieldName));
    }

    public byte[] encode(GenericRecord account) {
        return AvroBinary.encode(schema, account);
    }

    public GenericRecord decode(byte[] bytes) {
        return AvroBinary.decode(schema, bytes);
    }

    public Schema schema() {
        return schema;
    }
}
