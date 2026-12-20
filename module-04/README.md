# Module 4: Code Generation

**Intermediate · Payment initiation.** You will generate Java classes from schemas and use them instead of generic records.

Read the guide: [Code Generation and IDL in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-code-generation/)

## Table of Contents

- [Module 4: Code Generation](#module-4-code-generation)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Payment Initiation](#the-domain-a-payment-initiation)
  - [How the Build Generates the Classes](#how-the-build-generates-the-classes)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 4.1: Generating Classes with Maven](#section-41-generating-classes-with-maven)
    - [Section 4.2: Reading and Writing Specific Records](#section-42-reading-and-writing-specific-records)
    - [Section 4.3: Generator Options](#section-43-generator-options)
    - [Section 4.4: Avro IDL](#section-44-avro-idl)

## The Domain: a Payment Initiation

A payment initiation is a customer's request to move money to a creditor. The module uses three schema files, all of which the build turns into Java classes:

| File | Format | Generates | Used in |
| --- | --- | --- | --- |
| [`src/main/avro/payment-initiation.avsc`](src/main/avro/payment-initiation.avsc) | JSON schema | `PaymentInitiation`, `Creditor`, `Currency`, `Priority` | 4.1, 4.2 |
| [`src/main/avro/payment-status.avdl`](src/main/avro/payment-status.avdl) | Avro IDL | `PaymentStatusReport`, `PaymentStatus` | 4.4 |
| [`src/main/avro-options/beneficiary.avsc`](src/main/avro-options/beneficiary.avsc) | JSON schema | `Beneficiary` | 4.3 |

The generated classes go to `target/generated-sources/avro`, in the packages `com.javanibble.payments.initiation` and `com.javanibble.payments.beneficiary`, taken from the schemas' namespaces. They are rebuilt on every build, so never edit them.

## How the Build Generates the Classes

The [module POM](pom.xml) runs the `avro-maven-plugin` three times during `generate-sources`:

| Execution | Goal | Reads | Options |
| --- | --- | --- | --- |
| `generate-avro-sources`, from the parent POM | `schema` | `src/main/avro/*.avsc` | Defaults: strings are `CharSequence`, records have setters |
| `generate-avro-idl-sources` | `idl` | `src/main/avro/*.avdl` | Defaults |
| `generate-avro-sources-with-options` | `schema` | `src/main/avro-options/*.avsc` | `stringType=String`, `createSetters=false`, Optional getters for nullable fields |

Options apply to a whole execution, so a separate source folder and execution is how one schema gets different options from the rest.

The POM also copies `src/main/avro` to `avro/` on the classpath. That lets Section 4.4 parse, at runtime, the same IDL file that the build compiled.

Two settings in the [parent POM](../pom.xml) matter here: the plugin's source and output folders, and the trusted package `com.javanibble`, explained in Section 4.2.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-04` | 36 tests pass |
| Run one section's test class | `mvn test -pl module-04 -Dtest=PaymentFactoryTest` | 10 tests pass |
| Generate the classes only | `mvn generate-sources -pl module-04` | Classes in `module-04/target/generated-sources/avro` |

If your IDE shows the generated classes as missing, run `mvn generate-sources` once, then reload the Maven project so the IDE adds the generated sources folder.

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_04.section_NN`.

### Section 4.1: Generating Classes with Maven

| Java class | Test class |
| --- | --- |
| [`PaymentFactory`](src/main/java/com/javanibble/module_04/section_01/PaymentFactory.java) | [`PaymentFactoryTest`](src/test/java/com/javanibble/module_04/section_01/PaymentFactoryTest.java) |

**The schema is the source of truth.** The plugin's `schema` goal turns `.avsc` files into classes with getters and a builder. `build()` fails if a required field has no value.

**What the tests show**

- Getters are typed. Avro enums become Java enums, and the nested record becomes its own class, `Creditor`.
- The builder fills in schema defaults: `priority` is `NORMAL`.
- `build()` throws `AvroMissingFieldException` for a required field that was never set. Setting a required field to `null` fails straight away.
- `newBuilder(existing)` starts from a copy, so the original is unchanged.
- Generated classes have value equality, are also `GenericRecord`s, and carry their schema in `SCHEMA$`. That schema equals the parsed `.avsc` file.

### Section 4.2: Reading and Writing Specific Records

| Java class | Test class |
| --- | --- |
| [`PaymentSpecificCodec`](src/main/java/com/javanibble/module_04/section_02/PaymentSpecificCodec.java) | [`PaymentSpecificCodecTest`](src/test/java/com/javanibble/module_04/section_02/PaymentSpecificCodecTest.java) |

**Generated classes must be trusted.** `SpecificDatumReader` creates your classes by name, so Avro 1.12.2 requires their package to be listed as trusted.

**What the tests show**

- A round trip gives an equal `PaymentInitiation`. With the default `stringType`, decoded strings are `Utf8`.
- Specific and generic writers produce the same 74 bytes, and a generic reader can read specific bytes without the generated classes.
- The parent POM sets `org.apache.avro.SERIALIZABLE_PACKAGES` to `com.javanibble` for every test run.
- Without that trust, decoding throws `SecurityException: Forbidden com.javanibble.payments.initiation.PaymentInitiation! This class is not trusted…`.
- Classes can also be trusted one by one through `ClassSecurityValidator`.

The two trust tests change a JVM-wide setting and restore it afterwards. Each `SpecificData` remembers the classes it has already trusted, so they use a fresh `SpecificData` to make Avro check again. That is why `PaymentSpecificCodec` accepts a data model in its constructor.

### Section 4.3: Generator Options

| Java class | Test class |
| --- | --- |
| [`BeneficiaryMapper`](src/main/java/com/javanibble/module_04/section_03/BeneficiaryMapper.java) | [`BeneficiaryMapperTest`](src/test/java/com/javanibble/module_04/section_03/BeneficiaryMapperTest.java) |

**Plugin settings shape the Java API.** `stringType` switches from `CharSequence` to `String`; other options add `Optional` getters or remove setters. The binary format stays the same.

**What the tests show.** They compare `Beneficiary` with `PaymentInitiation`, which uses the defaults:

| | `PaymentInitiation` (defaults) | `Beneficiary` (options) |
| --- | --- | --- |
| String getter | `CharSequence getInstructionId()` | `String getName()` |
| Nullable getter | `CharSequence getRemittanceInformation()` | `Optional<String> getBic()` |
| Setters on the record | Yes | No; change a copy through the builder |
| Decoded strings | `Utf8` | `String` |

- `BeneficiaryMapper` converts to and from the application's own `Payee` record with no `toString()` calls and no `null` checks.
- `stringType=String` works by adding `"avro.java.string": "String"` to the generated schema, the property Module 2.1 set by hand.
- A `Beneficiary` writes exactly the same bytes as a generic record with the plain schema.

### Section 4.4: Avro IDL

| Java class | Test class |
| --- | --- |
| [`PaymentIdlLoader`](src/main/java/com/javanibble/module_04/section_04/PaymentIdlLoader.java) | [`PaymentIdlLoaderTest`](src/test/java/com/javanibble/module_04/section_04/PaymentIdlLoaderTest.java) |

**IDL is a shorter way to write schemas.** An `.avdl` file looks like Java and supports imports. Use the `idl` goal at build time or `IdlReader` at runtime.

[`payment-status.avdl`](src/main/avro/payment-status.avdl) declares its main schema with `schema PaymentStatusReport;`, imports `payment-initiation.avsc`, and uses doc comments, an enum default, `string?` and an array default.

**What the tests show**

- Parsing the file at runtime gives the same schema as the class the build generated from it.
- The imported type equals `PaymentInitiation`'s schema, and the file sees all six named types.
- Doc comments become `doc`. `string? reasonCode = null` becomes `["null", "string"]` with a `null` default.
- IDL without imports can be parsed from text. Without a `schema` declaration there is no main schema.
- A syntax error reports its line and column.
- IDL with an `import` can't be parsed from bare text, because there is no folder to resolve the import against. `PaymentIdlLoader.load` passes the file's location for that reason.

The `schema` declaration must come before any `import`. Otherwise the `idl` goal fails with `extraneous input 'schema'`.
