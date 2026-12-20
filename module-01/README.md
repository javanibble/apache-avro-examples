# Module 1: Foundations

**Beginner · Customer profile.** You will define a schema, create a record, and write and read it in each of Avro's basic formats.

Read the guide: [Getting Started With Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-getting-started/)

## Table of Contents

- [Module 1: Foundations](#module-1-foundations)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Customer Profile](#the-domain-a-customer-profile)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 1.1: Your First Schema](#section-11-your-first-schema)
    - [Section 1.2: Your First Record](#section-12-your-first-record)
    - [Section 1.3: Binary Round Trip](#section-13-binary-round-trip)
    - [Section 1.4: The Writer's Schema](#section-14-the-writers-schema)
    - [Section 1.5: Your First Data File](#section-15-your-first-data-file)
    - [Section 1.6: JSON Encoding](#section-16-json-encoding)

## The Domain: a Customer Profile

Every section works with one schema, [`customer.avsc`](src/main/resources/schemas/customer.avsc), a customer profile held by a bank. It is read at runtime, so it lives in `src/main/resources/schemas`.

| Field | Avro type | Example |
| --- | --- | --- |
| `customerId` | `string` | `"C-1001"` |
| `fullName` | `string` | `"Ann Smith"` |
| `email` | `string` | `"ann@example.com"` |
| `preferredName` | `["null", "string"]`, default `null` | `null` or `"Annie"` |
| `yearOfBirth` | `int` | `1990` |
| `marketingConsent` | `boolean` | `true` |

The optional `preferredName` is there so that Sections 1.3 and 1.6 can show how a union is encoded. Most tests use the same customer, Ann Smith, whose record is 37 bytes in Avro binary.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-01` | 42 tests pass |
| Run one section's test class | `mvn test -pl module-01 -Dtest=CustomerSchemaTest` | 8 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_01.section_NN`. Later sections reuse the classes from earlier ones: every section loads the schema through `CustomerSchema`, and most build their records with `CustomerRecordFactory`.

### Section 1.1: Your First Schema

| Java class | Test class |
| --- | --- |
| [`CustomerSchema`](src/main/java/com/javanibble/module_01/section_01/CustomerSchema.java) | [`CustomerSchemaTest`](src/test/java/com/javanibble/module_01/section_01/CustomerSchemaTest.java) |

**A schema describes the data.** It is a JSON document, usually an `.avsc` file. `SchemaParser` turns it into a `Schema` object you can inspect.

**What the tests show**

- The schema's name, namespace, full name and documentation.
- Fields keep the order they are declared in, and each has a position and a type.
- `preferredName` is a union of `null` and `string`, with a default of `null`.
- `toString()` prints the schema back as JSON, which parses to an equal schema.
- A record without fields throws `SchemaParseException`, and an unknown type name throws `AvroTypeException`.

### Section 1.2: Your First Record

| Java class | Test class |
| --- | --- |
| [`CustomerRecordFactory`](src/main/java/com/javanibble/module_01/section_02/CustomerRecordFactory.java) | [`CustomerRecordFactoryTest`](src/test/java/com/javanibble/module_01/section_02/CustomerRecordFactoryTest.java) |

**Generic records need no generated classes.** `GenericRecord` works like a map limited to the schema's fields. Setting an unknown field throws `AvroRuntimeException`.

**What the tests show**

- Values are read by field name or by position.
- Setting or reading an unknown field throws `AvroRuntimeException: Not a valid schema field`.
- Records with the same values are equal, and `toString()` prints them as JSON.
- `put` does not check the type of a value. A `String` in an `int` field is accepted until the record is written.

### Section 1.3: Binary Round Trip

| Java class | Test class |
| --- | --- |
| [`CustomerBinaryCodec`](src/main/java/com/javanibble/module_01/section_03/CustomerBinaryCodec.java) | [`CustomerBinaryCodecTest`](src/test/java/com/javanibble/module_01/section_03/CustomerBinaryCodecTest.java) |

**Binary data holds values only.** Field names and types stay in the schema, so the bytes are small. A `DatumWriter` walks the record and an `Encoder` writes the bytes; forgetting `flush()` loses data.

**What the tests show**

- Encoding and decoding gives an equal record.
- The exact 37 bytes for Ann Smith: a length before each string, `00` for the null union branch, `8c 1f` for 1990 as a zig-zag variable-length integer, and `01` for `true`. No field names appear.
- Decoded strings are `Utf8`, not `String`. Module 2.1 returns to this.
- Without `flush()`, nothing reaches the output stream.
- A missing required value throws `NullPointerException`, and a value of the wrong type throws `ClassCastException`. Both happen when writing, not when calling `put`.

### Section 1.4: The Writer's Schema

| Java class | Test class |
| --- | --- |
| [`RawCustomerReader`](src/main/java/com/javanibble/module_01/section_04/RawCustomerReader.java) | [`RawCustomerReaderTest`](src/test/java/com/javanibble/module_01/section_04/RawCustomerReaderTest.java) |

**Bytes mean nothing without the schema that wrote them.** Decoding with a different schema gives wrong values or an error.

**What the tests show.** Each test decodes the same bytes with a different schema:

| Schema used to read | Outcome |
| --- | --- |
| The writer's schema | Correct values, and every byte is used |
| `fullName` and `email` swapped | No error, but the two values are swapped |
| `customerId` declared as `int` | `AvroRuntimeException: Malformed data. Length is negative: -34` |
| An extra field at the end | `EOFException`, because the data runs out |
| Only the first two fields | No error, and the remaining bytes are silently ignored |

### Section 1.5: Your First Data File

| Java class | Test class |
| --- | --- |
| [`CustomerFileStore`](src/main/java/com/javanibble/module_01/section_05/CustomerFileStore.java) | [`CustomerFileStoreTest`](src/test/java/com/javanibble/module_01/section_05/CustomerFileStoreTest.java) |

**A container file carries its own schema.** `DataFileWriter` stores the schema in the header, so a reader needs nothing else.

**What the tests show**

- Records come back in the order they were written, read without supplying a schema.
- The schema stored in the file equals the writer's schema.
- The file starts with the magic bytes `Obj` and `1`, and the header holds the schema as JSON.
- A file with one 37-byte record is several hundred bytes, so container files suit many records.
- A file with no records still holds the schema.

The tests write to a JUnit `@TempDir`, so they leave no files behind.

### Section 1.6: JSON Encoding

| Java class | Test class |
| --- | --- |
| [`CustomerJsonCodec`](src/main/java/com/javanibble/module_01/section_06/CustomerJsonCodec.java) | [`CustomerJsonCodecTest`](src/test/java/com/javanibble/module_01/section_06/CustomerJsonCodecTest.java) |

**Avro JSON is not ordinary JSON.** It still needs the schema, and non-null union values are wrapped with their type, as in `{"string": "Ann"}`. It suits debugging, not public APIs.

**What the tests show**

- A `null` union value is a plain `null`, but `"Annie"` is written as `{"string":"Annie"}`.
- Encoding and decoding gives an equal record, in compact or indented form.
- Ordinary JSON with an unwrapped union value throws `AvroTypeException: Expected start-union`.
- A missing field is rejected even though it has a default. Defaults apply during schema resolution, which Module 7 covers.
- The same customer is 136 bytes as JSON and 37 bytes as binary.
