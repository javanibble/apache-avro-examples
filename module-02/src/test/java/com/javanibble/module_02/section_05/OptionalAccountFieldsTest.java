package com.javanibble.module_02.section_05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.AvroTypeException;
import org.apache.avro.JsonProperties;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.UnresolvedUnionException;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 2.5 – fields are required unless a union allows {@code null}.
 */
class OptionalAccountFieldsTest {

    private static final HexFormat HEX = HexFormat.of();

    private final OptionalAccountFields fields = new OptionalAccountFields();

    @Test
    void optionalFieldIsANullFirstUnionWithANullDefault() {
        Schema.Field nickname = fields.schema().getField("nickname");

        assertEquals(List.of(Schema.Type.NULL, Schema.Type.STRING),
            nickname.schema().getTypes().stream().map(Schema::getType).toList());
        assertEquals(JsonProperties.NULL_VALUE, nickname.defaultVal());
    }

    @Test
    void missingOptionalValueIsWrittenAsBranchZero() {
        GenericRecord account = fields.create("A");

        assertEquals(0, fields.branchOf(account, "nickname"));
        // "A" (02 41), then nickname, closedOnEpochDay and jointHolder: branch 0 each, no value.
        assertEquals("0241000000", HEX.formatHex(fields.encode(account)));
    }

    @Test
    void presentOptionalValueIsItsBranchFollowedByTheValue() {
        GenericRecord account = fields.withNickname(fields.create("A"), "Rainy day");

        assertEquals(1, fields.branchOf(account, "nickname"));
        // nickname: branch 1 (02), then "Rainy day" (12 + 9 bytes).
        assertEquals("0241" + "02" + "12" + HEX.formatHex("Rainy day".getBytes()) + "0000",
            HEX.formatHex(fields.encode(account)));
    }

    @Test
    void optionalValueCanBeARecord() {
        GenericRecord account = fields.withJointHolder(fields.create("A"), "Bob");

        GenericRecord decoded = fields.decode(fields.encode(account));

        assertEquals("Bob", ((GenericRecord) decoded.get("jointHolder")).get("fullName").toString());
    }

    @Test
    void optionalReadsCleanlyThroughOptional() {
        GenericRecord withNickname = fields.decode(fields.encode(fields.withNickname(fields.create("A"), "Rainy day")));
        GenericRecord without = fields.decode(fields.encode(fields.create("A")));

        assertEquals(Optional.of("Rainy day"), OptionalAccountFields.nicknameOf(withNickname));
        assertEquals(Optional.empty(), OptionalAccountFields.nicknameOf(without));
    }

    @Test
    void optionalFieldThatWasNeverSetIsWrittenAsNull() {
        GenericRecord account = new GenericData.Record(fields.schema());
        account.put("accountNumber", "A");

        assertNull(fields.decode(fields.encode(account)).get("nickname"));
    }

    @Test
    void requiredFieldRejectsNull() {
        NullPointerException e = assertThrows(NullPointerException.class, () -> fields.encode(fields.create(null)));

        assertEquals("null value for (non-nullable) string at SavingsAccount.accountNumber", e.getMessage());
    }

    @Test
    void valueThatMatchesNoBranchFailsWhenWriting() {
        GenericRecord account = fields.create("A");
        account.put("closedOnEpochDay", 20_000L); // a Long, but the union only allows int

        UnresolvedUnionException e = assertThrows(UnresolvedUnionException.class, () -> fields.encode(account));

        assertEquals("Not in union [\"null\",\"int\"]: java.lang.Long (field=closedOnEpochDay)", e.getMessage());
    }

    @Test
    void defaultThatMatchesNoBranchIsRejected() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> SchemaParser.parseSingle("""
            {"type": "record", "name": "SavingsAccount", "fields": [
              {"name": "nickname", "type": ["null", "string"], "default": 5}
            ]}
            """));

        assertEquals("Invalid default for field nickname: 5 not a [\"null\",\"string\"]", e.getMessage());
    }

    @Test
    void avro112AcceptsADefaultThatMatchesALaterBranch() {
        // Older versions and other languages reject this, so keep "null" first.
        Schema schema = SchemaParser.parseSingle("""
            {"type": "record", "name": "SavingsAccount", "fields": [
              {"name": "nickname", "type": ["string", "null"], "default": null}
            ]}
            """);

        assertTrue(schema.getField("nickname").hasDefaultValue());
    }

    @Test
    void unionCannotRepeatAType() {
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> SchemaParser.parseSingle("[\"null\", \"string\", \"null\"]"));

        assertEquals("Duplicate in union:null", e.getMessage());
    }

    @Test
    void unionCannotContainAUnion() {
        AvroRuntimeException e = assertThrows(AvroRuntimeException.class,
            () -> SchemaParser.parseSingle("[\"null\", [\"string\"]]"));

        assertTrue(e.getMessage().startsWith("Nested union"));
    }
}
