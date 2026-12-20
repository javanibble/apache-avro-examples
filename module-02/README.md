# Module 2: Schema Types

**Beginner · Bank account.** You will use every Avro type and learn which Java type each one becomes.

Read the guide: [Schema Types in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-schema-types/)

## Table of Contents

- [Module 2: Schema Types](#module-2-schema-types)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Bank Account](#the-domain-a-bank-account)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 2.1: Primitive Types](#section-21-primitive-types)
    - [Section 2.2: Nested Records](#section-22-nested-records)
    - [Section 2.3: Enums](#section-23-enums)
    - [Section 2.4: Arrays and Maps](#section-24-arrays-and-maps)
    - [Section 2.5: Unions and Optional Fields](#section-25-unions-and-optional-fields)
    - [Section 2.6: Fixed](#section-26-fixed)
    - [Section 2.7: Names and Namespaces](#section-27-names-and-namespaces)
  - [Avro Types and Their Generic Java Types](#avro-types-and-their-generic-java-types)

## The Domain: a Bank Account

Each section has its own schema in [`src/main/resources/schemas`](src/main/resources/schemas), all in the namespace `com.javanibble.accounts`. Each schema shows one group of types on a different part of a bank account.

| Section | Schema | Main type |
| --- | --- | --- |
| 2.1 | [`bank-account.avsc`](src/main/resources/schemas/bank-account.avsc) | `BankAccount`, with one field per primitive type |
| 2.2 | [`account-holder.avsc`](src/main/resources/schemas/account-holder.avsc) | `Account` → `AccountHolder` → `Address` |
| 2.3 | [`account-status.avsc`](src/main/resources/schemas/account-status.avsc) | `AccountStatusChange`, with the `AccountStatus` enum |
| 2.4 | [`account-activity.avsc`](src/main/resources/schemas/account-activity.avsc) | `AccountActivity`, with an array and two maps |
| 2.5 | [`savings-account.avsc`](src/main/resources/schemas/savings-account.avsc) | `SavingsAccount`, with optional fields |
| 2.6 | [`monthly-statement.avsc`](src/main/resources/schemas/monthly-statement.avsc) | `MonthlyStatement`, with the `Sha256` fixed type |
| 2.7 | [`current-account.avsc`](src/main/resources/schemas/current-account.avsc) | `CurrentAccount`, which reuses `Branch` and `Currency` by name |

Two helper classes in [`support`](src/main/java/com/javanibble/module_02/support) keep the section classes focused on their concept. [`Schemas`](src/main/java/com/javanibble/module_02/support/Schemas.java) loads a schema file, and [`AvroBinary`](src/main/java/com/javanibble/module_02/support/AvroBinary.java) encodes and decodes any value, as in Module 1.3. Because `AvroBinary` accepts any schema, a test can encode a single `int` or array and look at just those bytes.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-02` | 74 tests pass |
| Run one section's test class | `mvn test -pl module-02 -Dtest=AccountPrimitivesTest` | 15 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_02.section_NN`. Most tests check the exact bytes, written in hexadecimal, so you can see how each type is encoded.

### Section 2.1: Primitive Types

| Java class | Test class |
| --- | --- |
| [`AccountPrimitives`](src/main/java/com/javanibble/module_02/section_01/AccountPrimitives.java) | [`AccountPrimitivesTest`](src/test/java/com/javanibble/module_02/section_01/AccountPrimitivesTest.java) |

**There are eight primitives:** `null`, `boolean`, `int`, `long`, `float`, `double`, `bytes` and `string`. Generic readers return strings as `Utf8`, so comparing one with a `String` fails.

**What the tests show**

- The Java type each primitive decodes to.
- A decoded `Utf8` is not equal to a `String` with the same text, in either direction. `toString()` fixes the comparison, and so does comparing with a `Utf8`.
- The schema property `"avro.java.string": "String"` makes the reader return `String` instead.
- The 44 bytes of a whole account, broken down by field. The `null` field takes no bytes.
- `int` and `long` use zig-zag variable-length encoding: `-1` and `63` take 1 byte, `64` takes 2, and the largest `long` takes 10.
- `float` is always 4 bytes and `double` 8. A string's length counts UTF-8 bytes, so `"ä"` has length 2.

### Section 2.2: Nested Records

| Java class | Test class |
| --- | --- |
| [`AccountHolderRecords`](src/main/java/com/javanibble/module_02/section_02/AccountHolderRecords.java) | [`AccountHolderRecordsTest`](src/test/java/com/javanibble/module_02/section_02/AccountHolderRecordsTest.java) |

**Records are ordered fields.** A field can itself be a record, and fields are encoded in the order they are declared.

**What the tests show**

- Each nested record is built with the schema taken from its parent field, and read back by stepping through the levels.
- An account's bytes are exactly its account number's bytes followed by its holder's bytes. Nothing marks where a nested record starts or ends.
- A missing nested record throws `NullPointerException`, and a wrong value deep inside throws `ClassCastException` with the full path, `Account.holder.address`.

### Section 2.3: Enums

| Java class | Test class |
| --- | --- |
| [`AccountStatusEnum`](src/main/java/com/javanibble/module_02/section_03/AccountStatusEnum.java) | [`AccountStatusEnumTest`](src/test/java/com/javanibble/module_02/section_03/AccountStatusEnumTest.java) |

**An enum is written as a position.** The bytes hold the symbol's index, so symbol order is part of the format.

**What the tests show**

- `PENDING` to `CLOSED` are written as the single bytes `00`, `02`, `04` and `06`.
- Reading `ACTIVE` with a schema that swaps two symbols gives `FROZEN`, with no error.
- A decoded value is a `GenericData.EnumSymbol`, not a `String`.
- An unknown symbol, or a plain `String`, fails when writing.
- Symbols must be valid, unique names: `ON-HOLD` and a repeated symbol are both rejected when the schema is parsed.

### Section 2.4: Arrays and Maps

| Java class | Test class |
| --- | --- |
| [`AccountCollections`](src/main/java/com/javanibble/module_02/section_04/AccountCollections.java) | [`AccountCollectionsTest`](src/test/java/com/javanibble/module_02/section_04/AccountCollectionsTest.java) |

**Collections hold one element type.** Map keys are always strings. To mix types, use a union as the element type.

**What the tests show**

- A decoded array is a `GenericData.Array`. A decoded map has `Utf8` keys, so `map.get("atm")` returns `null`.
- `dailyLimitInCents` compares keys as text, so it works before and after decoding.
- A map of `["string", "long", "boolean"]` holds mixed values, but a `Double` fails with `UnresolvedUnionException`.
- An array is written in blocks: a count, the items, then `00`. An empty array is the single byte `00`.
- A non-string Java map key is written as its text, so the key `1` comes back as `"1"`.

### Section 2.5: Unions and Optional Fields

| Java class | Test class |
| --- | --- |
| [`OptionalAccountFields`](src/main/java/com/javanibble/module_02/section_05/OptionalAccountFields.java) | [`OptionalAccountFieldsTest`](src/test/java/com/javanibble/module_02/section_05/OptionalAccountFieldsTest.java) |

**Fields are required unless a union allows `null`.** The usual optional field is `["null", "string"]` with a default of `null`.

**What the tests show**

- A union value is written as its branch index, then the value. A missing nickname is `00`; `"Rainy day"` is `02`, then the string.
- An optional value can be a whole record.
- `nicknameOf` turns the field into an `Optional<String>`, hiding both `null` and `Utf8`.
- A required field with `null` throws `NullPointerException`. A `Long` in an `["null", "int"]` union throws `UnresolvedUnionException`.
- A default that matches no branch is rejected when parsing. Avro 1.12 accepts a default that matches a later branch, such as `["string", "null"]` with `null`. Older versions and other languages don't, so keep `"null"` first.
- A union can't repeat a type or contain another union.

### Section 2.6: Fixed

| Java class | Test class |
| --- | --- |
| [`StatementChecksum`](src/main/java/com/javanibble/module_02/section_06/StatementChecksum.java) | [`StatementChecksumTest`](src/test/java/com/javanibble/module_02/section_06/StatementChecksumTest.java) |

**`fixed` is for bytes of known length.** A SHA-256 checksum is always 32 bytes, so no length is stored.

**What the tests show**

- The same digest takes 32 bytes as `fixed` and 33 as `bytes`.
- A decoded checksum is a `GenericFixed`, and it still verifies against the content. Changed content doesn't.
- A `fixed` value that is too short fails when writing. One that is too long is **silently cut** to the declared size, so check the length yourself.
- A `fixed` type without a size is rejected when parsing.

### Section 2.7: Names and Namespaces

| Java class | Test class |
| --- | --- |
| [`AccountSchemaNames`](src/main/java/com/javanibble/module_02/section_07/AccountSchemaNames.java) | [`AccountSchemaNamesTest`](src/test/java/com/javanibble/module_02/section_07/AccountSchemaNamesTest.java) |

**Named types have one definition.** Records, enums and fixed types have a full name; define it once, then refer to it by name.

**What the tests show**

- `Branch` has no namespace of its own, so it inherits `com.javanibble.accounts`. `Currency` is defined with a full name in `com.javanibble.reference`.
- A reference by name gives the same `Schema` object as the definition, and the printed schema defines each type once.
- A short name is looked up in the enclosing namespace, so it can't find a type in another namespace, and the error shows the full name it tried.
- A second, different definition of `Branch` throws `Can't redefine`. Avro 1.12 tolerates an identical second definition, but it is never needed.
- The same short name is fine in two different namespaces. A name can't start with a digit.

## Avro Types and Their Generic Java Types

| Avro type | Written as | Generic Java type when read |
| --- | --- | --- |
| `null` | Nothing | `null` |
| `boolean` | 1 byte | `Boolean` |
| `int`, `long` | Zig-zag variable-length, 1 to 5 or 10 bytes | `Integer`, `Long` |
| `float`, `double` | 4 or 8 bytes, little-endian | `Float`, `Double` |
| `bytes` | Length, then the bytes | `ByteBuffer` |
| `string` | Length, then UTF-8 bytes | `Utf8` |
| `record` | Each field in order | `GenericData.Record` |
| `enum` | Index of the symbol | `GenericData.EnumSymbol` |
| `array` | Blocks of items, ended by `00` | `GenericData.Array` |
| `map` | Blocks of key-value pairs, ended by `00` | `HashMap` with `Utf8` keys |
| union | Branch index, then the value | The value of the chosen branch |
| `fixed` | Exactly the declared number of bytes | `GenericData.Fixed` |
