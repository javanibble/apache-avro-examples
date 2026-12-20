# Module 3: Building and Validating

**Beginner · Card payment.** You will build schemas in Java and catch bad schemas and bad data early.

Read the guide: [Building and Validating Schemas in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-building-validating/)

## Table of Contents

- [Module 3: Building and Validating](#module-3-building-and-validating)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Card Payment](#the-domain-a-card-payment)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 3.1: SchemaBuilder](#section-31-schemabuilder)
    - [Section 3.2: Defaults and Record Builders](#section-32-defaults-and-record-builders)
    - [Section 3.3: Validating Data](#section-33-validating-data)
    - [Section 3.4: Invalid Schemas](#section-34-invalid-schemas)
    - [Section 3.5: Multi-File Schemas](#section-35-multi-file-schemas)
  - [Where Each Mistake Is Caught](#where-each-mistake-is-caught)

## The Domain: a Card Payment

The main schema is [`card-payment.avsc`](src/main/resources/schemas/card-payment.avsc), a card payment authorised at a merchant, in the namespace `com.javanibble.payments`.

| Field | Avro type | Default |
| --- | --- | --- |
| `paymentId` | `string` | None |
| `cardToken` | `string`, a token in place of the card number | None |
| `amountInCents` | `long` | None |
| `currency` | enum `Currency`: `EUR`, `GBP`, `USD` | None |
| `merchant` | record `Merchant`: `merchantId`, `name`, `categoryCode` | None |
| `channel` | enum `Channel`: `CHIP`, `CONTACTLESS`, `ONLINE` | `CHIP` |
| `installments` | `int` | `1` |
| `threeDSecure` | `boolean` | `false` |
| `reference` | `["null", "string"]` | `null` |

The other schemas support single sections:

| Schema | Used in | Purpose |
| --- | --- | --- |
| [`card-payment-v1.avsc`](src/main/resources/schemas/card-payment-v1.avsc) | 3.2 | An older version without the four defaulted fields |
| [`multi-file/money.avsc`](src/main/resources/schemas/multi-file/money.avsc) | 3.5 | `com.javanibble.common.Money`, a type shared between files |
| [`multi-file/payment.avsc`](src/main/resources/schemas/multi-file/payment.avsc) | 3.5 | `Payment`, which refers to `Money` |
| [`multi-file/refund.avsc`](src/main/resources/schemas/multi-file/refund.avsc) | 3.5 | `Refund`, which also refers to `Money` |

As in Module 2, [`Schemas`](src/main/java/com/javanibble/module_03/support/Schemas.java) and [`AvroBinary`](src/main/java/com/javanibble/module_03/support/AvroBinary.java) in the `support` package load schemas and encode values. This module's `AvroBinary` can also decode with a writer's and a reader's schema, which Section 3.2 needs.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-03` | 57 tests pass |
| Run one section's test class | `mvn test -pl module-03 -Dtest=PaymentSchemaBuilderTest` | 12 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_03.section_NN`.

### Section 3.1: SchemaBuilder

| Java class | Test class |
| --- | --- |
| [`PaymentSchemaBuilder`](src/main/java/com/javanibble/module_03/section_01/PaymentSchemaBuilder.java) | [`PaymentSchemaBuilderTest`](src/test/java/com/javanibble/module_03/section_01/PaymentSchemaBuilderTest.java) |

**Schemas can be built in code.** The fluent API produces the same `Schema` as an `.avsc` file and suits schemas known only at runtime.

**What the tests show**

- The built schema equals the parsed `card-payment.avsc`, and prints as the same JSON.
- `Schema.equals` ignores `doc`, so two schemas can be equal and still print differently.
- The currency list can come from configuration at runtime.
- Shortcuts such as `requiredString` and `optionalString` give the usual shapes, and typed defaults such as `intDefault(1)` can't have the wrong type.
- The builder checks names like the parser does: `Card Payment`, `EU R` and a repeated symbol are rejected.
- The builder *does* accept an enum with no symbols, which could never hold a value. `cardPayment(List)` checks for an empty currency list itself.

### Section 3.2: Defaults and Record Builders

| Java class | Test class |
| --- | --- |
| [`PaymentDefaults`](src/main/java/com/javanibble/module_03/section_02/PaymentDefaults.java) | [`PaymentDefaultsTest`](src/test/java/com/javanibble/module_03/section_02/PaymentDefaultsTest.java) |

**Defaults do not apply when writing.** `GenericRecordBuilder` fills them in, and readers use them for missing fields. A plain `GenericData.Record` does neither.

**What the tests show**

- `GenericRecordBuilder` fills in all four defaults, and turns the enum default into an `EnumSymbol`.
- `build()` throws `AvroMissingFieldException` when a field with no default isn't set.
- A plain `GenericData.Record` leaves the defaulted fields `null`, and writing it fails: `value null is not a Channel`.
- Bytes written with version 1 can be read as the current version. The reader fills in the four missing fields from their defaults.
- Reading those old bytes with *only* the new schema runs out of data, as in Module 1.4.
- `Field.defaultVal()` returns the default as it appears in the JSON, such as `"CHIP"`. `GenericData.getDefaultValue` returns the value a record holds, such as an `EnumSymbol`.

### Section 3.3: Validating Data

| Java class | Test class |
| --- | --- |
| [`PaymentValidator`](src/main/java/com/javanibble/module_03/section_03/PaymentValidator.java) | [`PaymentValidatorTest`](src/test/java/com/javanibble/module_03/section_03/PaymentValidatorTest.java) |

**Avro checks types, not business rules.** `GenericData.validate` tells you whether a record fits its schema. A negative amount still passes.

**What the tests show**

- A payment of `-500` cents matches the schema. Only the business rules reject it.
- `validate` reports every business rule that fails, not just the first: amount limit, card token, merchant category code and installments.
- A wrong Java type, a missing required value, a plain `String` for an enum, an unknown symbol, and a mistake inside the nested merchant all fail to match.
- Where the writer throws, `validate` returns `false`.
- `validate` is stricter than the writer: an `Integer` in a `long` field doesn't validate, but the writer converts it without complaint.

### Section 3.4: Invalid Schemas

| Java class | Test class |
| --- | --- |
| [`PaymentSchemaRules`](src/main/java/com/javanibble/module_03/section_04/PaymentSchemaRules.java) | [`PaymentSchemaRulesTest`](src/test/java/com/javanibble/module_03/section_04/PaymentSchemaRulesTest.java) |

**Bad schemas fail at parse time.** Illegal names throw `SchemaParseException`, and a default of the wrong type throws `AvroTypeException`.

**What the tests show.** Each broken schema and the exception it causes:

| Mistake | Exception |
| --- | --- |
| A space, a dash or a leading digit in a name | `SchemaParseException` |
| A record without a name, a field without a type | `SchemaParseException` |
| An enum's own `default` that isn't one of its symbols | `SchemaParseException` |
| Text that isn't JSON | `SchemaParseException` |
| A default of the wrong type, out of range, or a decimal for an `int` | `AvroTypeException` |
| A type named after a primitive, such as `string` | `AvroTypeException` |
| A reference to an unknown type | `AvroTypeException` |
| A field name used twice | `AvroRuntimeException` |

Two mistakes need extra help:

- **A field default that isn't a symbol of its enum passes the parser.** It only fails when the default is first used. `checkDefaults` converts every default, including in nested records, so the problem appears at parse time.
- **Non-ASCII names, such as `Zahlungsempfänger`, are accepted by default.** Other Avro implementations only accept ASCII. `parsePortable` uses `NameValidator.STRICT_VALIDATOR` to reject them.

### Section 3.5: Multi-File Schemas

| Java class | Test class |
| --- | --- |
| [`PaymentSchemaLoader`](src/main/java/com/javanibble/module_03/section_05/PaymentSchemaLoader.java) | [`PaymentSchemaLoaderTest`](src/test/java/com/javanibble/module_03/section_05/PaymentSchemaLoaderTest.java) |

**One parser shares types between files.** Reusing a `SchemaParser` lets `payment.avsc` refer to a type in `money.avsc`, in either order.

**What the tests show**

- The three files load with `money.avsc` first or last, and the result is the same.
- `Payment.amount`, `Payment.fee` and `Refund.amount` all hold the same `Money` schema object.
- `payment.avsc` on its own fails with `Undefined schema: com.javanibble.common.Money`.
- A resolved schema prints with `Money` included, so its JSON parses on its own.
- Parsing the same file twice is harmless.

The order doesn't matter because references are resolved when you ask for a schema, not when a file is parsed. That's why `PaymentSchemaLoader.load` parses every file first and only then calls `mainSchema()`.

## Where Each Mistake Is Caught

| Mistake | Caught when | By |
| --- | --- | --- |
| Illegal name, wrong default type, unknown type | Parsing the schema | `SchemaParser`, `SchemaBuilder` |
| Field default that isn't a symbol of its enum | First use of the default | `GenericRecordBuilder`, the reader, or `checkDefaults` |
| Required field not set | `build()` | `GenericRecordBuilder` |
| Wrong Java type or `null` in a required field | Writing, or checking first | The writer, or `GenericData.validate` |
| A value that fits the type but breaks a rule | Only if you check | Your own code, such as `businessRuleViolations` |
