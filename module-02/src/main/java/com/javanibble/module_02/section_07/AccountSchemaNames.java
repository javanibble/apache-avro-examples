package com.javanibble.module_02.section_07;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.javanibble.module_02.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;

/**
 * Module 2.7 – names and namespaces.
 * <p>
 * Records, enums and fixed types are <em>named types</em>. Each has a full name,
 * made of a namespace and a name, such as {@code com.javanibble.accounts.Branch}.
 * A named type is defined once, then referred to by name wherever it is used
 * again. Defining the same name a second time with a different definition
 * throws {@link org.apache.avro.SchemaParseException}. An identical second
 * definition is tolerated, but it is never needed.
 * <p>
 * A named type without its own namespace inherits the namespace of the type
 * that encloses it. A short name such as {@code "Branch"} is resolved in that
 * namespace, so a type in another namespace needs its full name.
 * <p>
 * Primitive types, arrays, maps and unions have no names, which is why
 * Section 2.4 could not refer to an array type by name.
 */
public final class AccountSchemaNames {

    public static final String RESOURCE = "/schemas/current-account.avsc";

    private final SchemaParser.ParseResult parsed = Schemas.loadAll(RESOURCE);

    public Schema accountSchema() {
        return parsed.mainSchema();
    }

    /** Every named type the file defines, by full name, in alphabetical order. */
    public Map<String, Schema> namedTypes() {
        Map<String, Schema> types = new TreeMap<>();
        for (Schema schema : parsed.parsedNamedSchemas()) {
            types.put(schema.getFullName(), schema);
        }
        return types;
    }

    /** The full names of the named types, in alphabetical order. */
    public List<String> fullNames() {
        return List.copyOf(namedTypes().keySet());
    }

    /** The schema of one field of the account. */
    public Schema fieldSchema(String fieldName) {
        return accountSchema().getField(fieldName).schema();
    }
}
