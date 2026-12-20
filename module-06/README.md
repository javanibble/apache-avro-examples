# Module 6: Logical Types

**Intermediate · Account transaction.** You will store dates, money and identifiers safely, then define a type of your own.

Read the guide: [Logical Types in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-logical-types/)

## Table of Contents

- [Module 6: Logical Types](#module-6-logical-types)
  - [Table of Contents](#table-of-contents)
  - [The Domain: an Account Transaction](#the-domain-an-account-transaction)
  - [Building a Custom Logical Type into Generated Code](#building-a-custom-logical-type-into-generated-code)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 6.1: What a Logical Type Is](#section-61-what-a-logical-type-is)
    - [Section 6.2: Decimals and Money](#section-62-decimals-and-money)
    - [Section 6.3: Timestamps](#section-63-timestamps)
    - [Section 6.4: UUIDs and Durations](#section-64-uuids-and-durations)
    - [Section 6.5: Custom Logical Types](#section-65-custom-logical-types)
    - [Section 6.6: Logical Types in Generated Classes](#section-66-logical-types-in-generated-classes)

## The Domain: an Account Transaction

Each of Sections 6.1 to 6.5 looks at one part of a bank account transaction, using a small schema read at runtime from [`src/main/resources/schemas`](src/main/resources/schemas). Section 6.6 puts all the parts together in one generated class.

| Schema | Record | Logical types | Used in |
| --- | --- | --- | --- |
| [`value-date.avsc`](src/main/resources/schemas/value-date.avsc) | `ValueDatedEntry` | `date` | 6.1 |
| [`transaction-amount.avsc`](src/main/resources/schemas/transaction-amount.avsc) | `TransactionAmount` | `decimal(12, 2)` | 6.2 |
| [`booking.avsc`](src/main/resources/schemas/booking.avsc) | `Booking` | `timestamp-millis`, `timestamp-micros`, `timestamp-nanos`, `local-timestamp-millis` | 6.3 |
| [`transaction-identifiers.avsc`](src/main/resources/schemas/transaction-identifiers.avsc) | `TransactionIdentifiers` | `uuid` on a `string` and on a `fixed`, `duration` | 6.4 |
| [`iban-transfer.avsc`](src/main/resources/schemas/iban-transfer.avsc) | `IbanTransfer` | `iban`, a custom type | 6.5 |
| [`account-transaction.avsc`](src/main/avro/account-transaction.avsc) | `AccountTransaction`, generated | All of the above except the timestamps other than millis, and `duration` | 6.6 |

[`Iban`](src/main/java/com/javanibble/transactions/Iban.java) is the domain type for Section 6.5: a Java record that checks an IBAN's format and its mod-97 check digits when it is created.

## Building a Custom Logical Type into Generated Code

The `iban` logical type is defined in Java, in Section 6.5. For Section 6.6 the Avro Maven plugin must load that Java code *while it generates* `AccountTransaction`, so it can give the class an `Iban` getter. But Maven normally compiles Java code after it generates sources.

The [module POM](pom.xml) solves this with an extra compiler execution that runs first, in the `initialize` phase, and compiles only `Iban` and the Section 6.5 classes:

```xml
<execution>
    <id>compile-custom-logical-types</id>
    <phase>initialize</phase>
    <goals>
        <goal>compile</goal>
    </goals>
    <configuration>
        <includes>
            <include>com/javanibble/transactions/Iban.java</include>
            <include>com/javanibble/module_06/section_05/*.java</include>
        </includes>
    </configuration>
</execution>
```

The plugin then finds them in `target/classes`, through these settings:

```xml
<enableDecimalLogicalType>true</enableDecimalLogicalType>
<customLogicalTypeFactories>
    <customLogicalTypeFactory>com.javanibble.module_06.section_05.IbanLogicalTypeFactory</customLogicalTypeFactory>
</customLogicalTypeFactories>
<customConversions>
    <customConversion>com.javanibble.module_06.section_05.IbanConversion</customConversion>
</customConversions>
```

In a real project, the logical type would live in its own library, added to the plugin as a dependency.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-06` | 53 tests pass |
| Run one section's test class | `mvn test -pl module-06 -Dtest=ValueDateCodecTest` | 11 tests pass |
| See the generated class | `mvn generate-sources -pl module-06` | Writes `AccountTransaction.java` to `target/generated-sources/avro` |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_06.section_NN`.

One rule applies to every section: **an invalid logical type is silently ignored.** If the attributes are wrong for the base type, the parser doesn't throw an error. It drops the logical type, so `getLogicalType()` returns `null` and the field is read as its base type. Several tests show this, because it's easy to miss.

### Section 6.1: What a Logical Type Is

| Java class | Test class |
| --- | --- |
| [`ValueDateCodec`](src/main/java/com/javanibble/module_06/section_01/ValueDateCodec.java) | [`ValueDateCodecTest`](src/test/java/com/javanibble/module_06/section_01/ValueDateCodecTest.java) |

**A logical type adds meaning to a basic type.** `date` is an `int` counting days since 1970-01-01. A reader that does not know the logical type still reads the `int`.

**What the tests show**

- The `valueDate` field has the type `int` with the logical type `date`.
- A reader with the date conversion gets a `LocalDate`. A reader without it gets an `Integer`: 2026-12-15 is day 20,802.
- Dates before 1970 are negative: 1969-07-20 is day -165.
- The bytes are just the `int`: `T-1` and 2026-12-15 take 7 bytes, `06 54 2d 31 84 c5 02`.
- `date` on a `string`, and an unknown name such as `bic`, are ignored without an error.

### Section 6.2: Decimals and Money

| Java class | Test class |
| --- | --- |
| [`MoneyCodec`](src/main/java/com/javanibble/module_06/section_02/MoneyCodec.java) | [`MoneyCodecTest`](src/test/java/com/javanibble/module_06/section_02/MoneyCodecTest.java) |

**Never store money as `double`.** `decimal` keeps exact digits with a fixed precision and scale. An amount that would need rounding is rejected.

**What the tests show**

- `0.1 + 0.2` is not `0.3` in a `double`, and `new BigDecimal(0.1)` reveals the 55 digits a `double` really holds.
- `1234.50` round-trips exactly. The bytes hold the unscaled integer `123450` as `01 e2 3a`, and the scale lives only in the schema.
- Negative amounts use two's complement: `-0.01` is the single byte `ff`.
- A smaller scale is padded: `1234.5` is read back as `1234.50`.
- A larger scale is rejected: `1234.505` throws `AvroTypeException: Cannot encode decimal with scale 3 as scale 2 without rounding in field amount`. Rounding is your decision, for example with `setScale(2, RoundingMode.HALF_EVEN)`.
- Precision 12 allows up to `9999999999.99`. One more digit throws `Cannot encode decimal with precision 13 as max precision 12`.
- A `decimal` whose scale is larger than its precision is ignored.

### Section 6.3: Timestamps

| Java class | Test class |
| --- | --- |
| [`BookingTimestamps`](src/main/java/com/javanibble/module_06/section_03/BookingTimestamps.java) | [`BookingTimestampsTest`](src/test/java/com/javanibble/module_06/section_03/BookingTimestampsTest.java) |

**An instant is not a local time.** `timestamp-*` maps to `Instant` and `local-timestamp-*` to `LocalDateTime`. Millisecond types drop finer precision.

**What the tests show**

- The same instant, `09:30:00.123456789Z`, comes back as `.123` from `timestamp-millis`, `.123456` from `timestamp-micros`, and unchanged from `timestamp-nanos`. The extra digits are dropped, not rounded.
- `timestamp-millis` stores milliseconds since 1970 in UTC, so 10:30 in Amsterdam and 04:30 in New York are the same value.
- `local-timestamp-millis` stores the clock reading as if it were UTC. 10:30 at the branch is stored one hour later than the 09:30Z instant it actually was, and nothing records the zone.
- A `long` holds about 292 years of nanoseconds, so `timestamp-nanos` ends in 2262. Writing a later instant throws `ArithmeticException`.

### Section 6.4: UUIDs and Durations

| Java class | Test class |
| --- | --- |
| [`TransactionIdentifiers`](src/main/java/com/javanibble/module_06/section_04/TransactionIdentifiers.java) | [`TransactionIdentifiersTest`](src/test/java/com/javanibble/module_06/section_04/TransactionIdentifiersTest.java) |

**The same value can have two sizes.** A `uuid` takes 37 bytes as a string and 16 as a `fixed`. A `duration` stores months, days and milliseconds separately.

**What the tests show**

- Both forms read back as the same `UUID`.
- As a `string`, a `uuid` is a length byte plus 36 characters: 37 bytes. As a `fixed(16)`, it is the raw 128 bits: 16 bytes.
- `uuid` on a `fixed` of any other size is ignored.
- A `duration` is a `fixed(12)`: three unsigned 32-bit little-endian numbers. One month, two days and one hour is `01000000 02000000 80ee3600`.
- Months, days and milliseconds stay separate, because a month has no fixed number of days.

Avro 1.12.2 has no Java conversion for `duration`, so [`TransactionIdentifiers.HoldPeriod`](src/main/java/com/javanibble/module_06/section_04/TransactionIdentifiers.java) does the conversion by hand. It also rejects negative parts, which the format can't store.

### Section 6.5: Custom Logical Types

| Java class | Test class |
| --- | --- |
| [`IbanLogicalType`](src/main/java/com/javanibble/module_06/section_05/IbanLogicalType.java), [`IbanLogicalTypeFactory`](src/main/java/com/javanibble/module_06/section_05/IbanLogicalTypeFactory.java), [`IbanConversion`](src/main/java/com/javanibble/module_06/section_05/IbanConversion.java) | [`IbanLogicalTypeTest`](src/test/java/com/javanibble/module_06/section_05/IbanLogicalTypeTest.java) |

**You can add domain types.** Register a `LogicalTypeFactory` and a `Conversion`, and a string field becomes a validated `Iban` object.

A custom logical type needs three parts, so this section has three classes:

| Class | Role |
| --- | --- |
| `IbanLogicalType` | Names the type `iban` and checks that the base type is a `string` |
| `IbanLogicalTypeFactory` | Lets the parser create the type when it sees `"logicalType": "iban"` |
| `IbanConversion` | Converts between the stored string and an `Iban` object |

**What the tests show**

- After registration, the parser gives `iban` fields an `IbanLogicalType`. An unregistered name, such as `bic`, is ignored.
- `iban` on an `int` fails `validate()`, so the parser ignores it too.
- A model with the conversion reads `Iban` objects. A model without it reads the same bytes as an ordinary `Utf8` string.
- A producer without the conversion can write an invalid IBAN. A reader with the conversion then fails: `IBAN check digits do not match: NL00ABNA0417164300`.

Registration is global and can't be undone. Once any code in the JVM registers `iban`, every parser recognises it. The generated class in Section 6.6 registers it too, so the tests register it first and use `bic` to show an unknown type.

### Section 6.6: Logical Types in Generated Classes

| Java class | Test class |
| --- | --- |
| [`TransactionFactory`](src/main/java/com/javanibble/module_06/section_06/TransactionFactory.java) | [`TransactionFactoryTest`](src/test/java/com/javanibble/module_06/section_06/TransactionFactoryTest.java) |

**Generated code can use rich Java types.** `enableDecimalLogicalType` gives `BigDecimal` getters, and `customConversions` adds your own types.

**What the tests show**

- `AccountTransaction` getters return `UUID`, `Iban`, `BigDecimal`, `LocalDate` and `Instant`, not `String`, `ByteBuffer`, `int` or `long`.
- A round trip through `toByteBuffer` and `fromByteBuffer` keeps every value.
- Loading the generated class registers the `iban` logical type.
- The schema inside the class still has its logical types, so other readers see them.
- The builder accepts an amount of `0.125`, but writing it fails: the decimal scale is checked when writing, not when setting.
- Changing one check digit in the bytes makes reading fail with `IBAN check digits do not match`.
