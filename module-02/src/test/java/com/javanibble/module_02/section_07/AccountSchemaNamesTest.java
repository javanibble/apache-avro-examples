package com.javanibble.module_02.section_07;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.apache.avro.SchemaParser;
import org.junit.jupiter.api.Test;

/**
 * Module 2.7 – named types have one definition.
 */
class AccountSchemaNamesTest {

    private final AccountSchemaNames names = new AccountSchemaNames();

    @Test
    void fileDefinesThreeNamedTypes() {
        assertEquals(List.of(
            "com.javanibble.accounts.Branch",
            "com.javanibble.accounts.CurrentAccount",
            "com.javanibble.reference.Currency"), names.fullNames());
    }

    @Test
    void nestedTypeInheritsTheEnclosingNamespace() {
        Schema branch = names.fieldSchema("homeBranch");

        assertEquals("Branch", branch.getName());
        assertEquals("com.javanibble.accounts", branch.getNamespace());
    }

    @Test
    void fullNameInTheDefinitionSetsADifferentNamespace() {
        Schema currency = names.fieldSchema("currency");

        assertEquals("Currency", currency.getName());
        assertEquals("com.javanibble.reference", currency.getNamespace());
    }

    @Test
    void referenceByNameIsTheSameSchema() {
        assertSame(names.fieldSchema("homeBranch"), names.fieldSchema("servicingBranch"));
        assertSame(names.fieldSchema("currency"), names.fieldSchema("overdraftCurrency"));
    }

    @Test
    void printedSchemaDefinesEachTypeOnceAndRefersToItAfterwards() {
        String json = names.accountSchema().toString();

        assertEquals(1, json.split("\"name\":\"Branch\"", -1).length - 1);
        assertTrue(json.contains("{\"name\":\"servicingBranch\",\"type\":\"Branch\""));
        assertTrue(json.contains("{\"name\":\"overdraftCurrency\",\"type\":\"com.javanibble.reference.Currency\""));
    }

    @Test
    void unknownNameIsRejected() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> SchemaParser.parseSingle("""
            {"type": "record", "name": "CurrentAccount", "namespace": "com.javanibble.accounts",
             "fields": [{"name": "homeBranch", "type": "Branch"}]}
            """));

        // The short name was resolved in the enclosing namespace before the lookup failed.
        assertEquals("Undefined schema: com.javanibble.accounts.Branch", e.getMessage());
    }

    @Test
    void shortNameDoesNotFindATypeInAnotherNamespace() {
        AvroTypeException e = assertThrows(AvroTypeException.class, () -> SchemaParser.parseSingle("""
            {"type": "record", "name": "CurrentAccount", "namespace": "com.javanibble.accounts",
             "fields": [
               {"name": "currency", "type": {"type": "enum", "name": "com.javanibble.reference.Currency", "symbols": ["EUR"]}},
               {"name": "overdraftCurrency", "type": "Currency"}
             ]}
            """));

        assertEquals("Undefined schema: com.javanibble.accounts.Currency", e.getMessage());
    }

    @Test
    void conflictingSecondDefinitionIsRejected() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> SchemaParser.parseSingle("""
            {"type": "record", "name": "CurrentAccount", "namespace": "com.javanibble.accounts",
             "fields": [
               {"name": "homeBranch", "type": {"type": "record", "name": "Branch",
                 "fields": [{"name": "code", "type": "string"}]}},
               {"name": "servicingBranch", "type": {"type": "record", "name": "Branch",
                 "fields": [{"name": "code", "type": "int"}]}}
             ]}
            """));

        assertEquals("Can't redefine: com.javanibble.accounts.Branch", e.getMessage());
    }

    @Test
    void sameShortNameIsFineInDifferentNamespaces() {
        Schema schema = SchemaParser.parseSingle("""
            {"type": "record", "name": "CurrentAccount", "namespace": "com.javanibble.accounts",
             "fields": [
               {"name": "postal", "type": {"type": "record", "name": "Address", "fields": []}},
               {"name": "branch", "type": {"type": "record", "name": "com.javanibble.branches.Address", "fields": []}}
             ]}
            """);

        assertEquals("com.javanibble.accounts.Address", schema.getField("postal").schema().getFullName());
        assertEquals("com.javanibble.branches.Address", schema.getField("branch").schema().getFullName());
    }

    @Test
    void namesMustStartWithALetterOrUnderscore() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> SchemaParser.parseSingle("""
            {"type": "record", "name": "1stAccount", "fields": []}
            """));

        assertEquals("Illegal initial character: 1stAccount", e.getMessage());
    }
}
