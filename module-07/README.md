# Module 7: Schema Evolution

**Intermediate to Advanced · Open banking consent.** You will change a schema over several versions without breaking old data or old readers.

Read the guide: [Schema Evolution in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-schema-evolution/)

## Table of Contents

- [Module 7: Schema Evolution](#module-7-schema-evolution)
  - [Table of Contents](#table-of-contents)
  - [The Domain: an Open Banking Consent](#the-domain-an-open-banking-consent)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 7.1: Schema Resolution](#section-71-schema-resolution)
    - [Section 7.2: Adding and Removing Fields](#section-72-adding-and-removing-fields)
    - [Section 7.3: Renaming with Aliases](#section-73-renaming-with-aliases)
    - [Section 7.4: Type Promotion](#section-74-type-promotion)
    - [Section 7.5: Evolving Enums and Unions](#section-75-evolving-enums-and-unions)
    - [Section 7.6: Checking Compatibility](#section-76-checking-compatibility)
    - [Section 7.7: Compatibility Policies](#section-77-compatibility-policies)

## The Domain: an Open Banking Consent

A consent is a customer's permission for a third party, such as a budgeting app, to access their accounts. Its schema changes over four versions, and each schema file is one step in that history. Files marked *mistake* show a change that breaks something.

| Schema | Change | Used in |
| --- | --- | --- |
| [`consent-v1.avsc`](src/main/resources/schemas/consent-v1.avsc) | The first version: `consentId`, `customerId`, `scope`, `maxPayments`, `expiresAt`, and an optional `note` | All |
| [`consent-view.avsc`](src/main/resources/schemas/consent-view.avsc) | A reader that wants only `expiresAt` and `consentId`, in that order | 7.1 |
| [`consent-v2.avsc`](src/main/resources/schemas/consent-v2.avsc) | Adds `channel`, with the default `"api"` | 7.2, 7.6 |
| [`consent-v2-no-default.avsc`](src/main/resources/schemas/consent-v2-no-default.avsc) | *Mistake:* adds `channel` without a default | 7.2, 7.6 |
| [`consent-v3.avsc`](src/main/resources/schemas/consent-v3.avsc) | Removes `note`, which has a default | 7.2, 7.6 |
| [`consent-v3-no-scope.avsc`](src/main/resources/schemas/consent-v3-no-scope.avsc) | *Mistake:* removes `scope`, which has no default | 7.2 |
| [`consent-v4.avsc`](src/main/resources/schemas/consent-v4.avsc) | Renames `customerId` to `psuId`, with the alias `customerId` | 7.3, 7.6 |
| [`consent-v4-no-alias.avsc`](src/main/resources/schemas/consent-v4-no-alias.avsc) | *Mistake:* the same rename without an alias | 7.3 |
| [`account-access-consent.avsc`](src/main/resources/schemas/account-access-consent.avsc) | Renames the record itself, with the alias `Consent` | 7.3 |

Section 7.5 follows a second record, `ConsentStatusChange`, in [`consent-status-v1.avsc`](src/main/resources/schemas/consent-status-v1.avsc), [`consent-status-v1-with-default.avsc`](src/main/resources/schemas/consent-status-v1-with-default.avsc) and [`consent-status-v2.avsc`](src/main/resources/schemas/consent-status-v2.avsc). Section 7.7 uses a short history of its own, in [`schemas/policy`](src/main/resources/schemas/policy). Section 7.4 builds its one-field schemas in code, one for each pair of types.

The module has no code generation: everything uses the generic data model, because evolution is about schemas, not Java classes.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-07` | 84 tests pass |
| Run one section's test class | `mvn test -pl module-07 -Dtest=ConsentReaderTest` | 7 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_07.section_NN`.

### Section 7.1: Schema Resolution

| Java class | Test class |
| --- | --- |
| [`ConsentReader`](src/main/java/com/javanibble/module_07/section_01/ConsentReader.java) | [`ConsentReaderTest`](src/test/java/com/javanibble/module_07/section_01/ConsentReaderTest.java) |

**Reading uses two schemas.** The writer's schema decodes the bytes and the reader's schema shapes the result. Fields match by name, not by position.

**What the tests show**

- With the same schema on both sides, every field comes back.
- The view gets only its two fields, in its own order. `consentId` is position 0 when written and position 1 when read.
- Writer fields the reader doesn't want are read and skipped.
- Reading without the writer's schema misreads the bytes. The view expects a `long` first but finds the string `C-1`: `Malformed data. Length is negative: -34`.
- The bytes are values only: six fields take 42 bytes.
- Avro 1.12.2's Java decoder doesn't compare record names, although the specification says they must match. Section 7.6's checker does compare them, so don't rely on this.

### Section 7.2: Adding and Removing Fields

| Java class | Test class |
| --- | --- |
| [`ConsentFieldEvolution`](src/main/java/com/javanibble/module_07/section_02/ConsentFieldEvolution.java) | [`ConsentFieldEvolutionTest`](src/test/java/com/javanibble/module_07/section_02/ConsentFieldEvolutionTest.java) |

**Defaults make change safe.** New readers need a default for each added field. Old readers need one for each field you remove.

| Change | Who meets the missing field | Who needs the default |
| --- | --- | --- |
| Add a field | A new reader, reading old data | The new schema |
| Remove a field | An old reader, reading new data | The old schema, so it must be there from the start |

**What the tests show**

- Version 2 reads version 1 data and fills `channel` with `"api"`. Data that has a `channel` keeps its own value.
- Without a default, the read fails: `…missing required field channel`.
- Version 1 reads version 2 data and ignores `channel`.
- Version 1 reads version 3 data and fills the removed `note` with its own default, `null`. Removing `scope`, which has no default, fails: `…missing required field scope`.
- `addedWithoutDefault` and `removedWithoutDefault` find these mistakes by comparing field names.
- Writers don't use defaults: writing a `null` `channel` throws `NullPointerException`.

### Section 7.3: Renaming with Aliases

| Java class | Test class |
| --- | --- |
| [`ConsentAliases`](src/main/java/com/javanibble/module_07/section_03/ConsentAliases.java) | [`ConsentAliasesTest`](src/test/java/com/javanibble/module_07/section_03/ConsentAliasesTest.java) |

**An alias links a new name to an old one.** It lives in the reader's schema, so old readers cannot find a renamed field unless it has a default.

**What the tests show**

- Version 4 reads `customerId` from version 1 data as `psuId`.
- Without the alias, a rename looks like a new field without a default: `…missing required field psuId`.
- `Schema.applyAliases` shows how it works: the reader renames the writer's schema before resolving.
- Version 1 can't read version 4 data: `…missing required field customerId`. The alias is in the writer's schema, where readers never look.
- If the old reader had a default for `customerId`, it would read that default instead. There's no error, but the customer is lost.
- A record can be renamed in the same way: `AccountAccessConsent` has the alias `Consent`.

A rename is only backward compatible, so upgrade the readers first.

### Section 7.4: Type Promotion

| Java class | Test class |
| --- | --- |
| [`ConsentTypePromotion`](src/main/java/com/javanibble/module_07/section_04/ConsentTypePromotion.java) | [`ConsentTypePromotionTest`](src/test/java/com/javanibble/module_07/section_04/ConsentTypePromotionTest.java) |

**Types can only widen.** `int` can be read as `long`, `float` or `double`, but not the reverse. `string` and `bytes` convert both ways.

| Written as | Can be read as |
| --- | --- |
| `int` | `long`, `float`, `double` |
| `long` | `float`, `double` |
| `float` | `double` |
| `string` | `bytes` |
| `bytes` | `string` |

**What the tests show**

- Each allowed promotion in the table, checked both by reading data and with `SchemaCompatibility`.
- A `long` can't be read as an `int`, even when the value fits: `Found long, expecting int`. The rule depends on the types, not the value.
- `double` to `float`, `float` to `long` and `int` to `string` are rejected too.
- Widening can still lose digits. 2<sup>53</sup> + 1 read as a `double` becomes 2<sup>53</sup>, and the `float` 0.1 read as a `double` shows its true value, `0.10000000149011612`.

### Section 7.5: Evolving Enums and Unions

| Java class | Test class |
| --- | --- |
| [`ConsentStatusEvolution`](src/main/java/com/javanibble/module_07/section_05/ConsentStatusEvolution.java) | [`ConsentStatusEvolutionTest`](src/test/java/com/javanibble/module_07/section_05/ConsentStatusEvolutionTest.java) |

**New values break old readers.** An enum `default` gives an old reader a fallback for unknown symbols. Unions have no such fallback.

**What the tests show**

- Version 1 fails on the new `EXPIRED` status: `No match for EXPIRED`.
- A version 1 enum with the default `UNKNOWN` reads `EXPIRED` as `UNKNOWN`.
- Old symbols still read, even without a default. The failure depends on the data, so tests with typical data can miss it.
- Symbols match by name: `AUTHORISED` is symbol 1 in version 1 and symbol 2 in version 2.
- An old reader fails on the new `ThirdPartyProvider` branch of `changedBy`, even with the enum default: `Found com.javanibble.consent.ThirdPartyProvider, expecting union[null, string]`. A `string` value still reads.

The enum default must be in the old reader's schema, so add it, with a symbol such as `UNKNOWN`, in the enum's first version.

### Section 7.6: Checking Compatibility

| Java class | Test class |
| --- | --- |
| [`ConsentCompatibilityChecker`](src/main/java/com/javanibble/module_07/section_06/ConsentCompatibilityChecker.java) | [`ConsentCompatibilityCheckerTest`](src/test/java/com/javanibble/module_07/section_06/ConsentCompatibilityCheckerTest.java) |

**Test compatibility in the build.** `SchemaCompatibility` compares a reader and a writer schema and reports the location and type of each problem.

**What the tests show**

- The build check: versions 1 to 4 form a history in which each version reads the one before.
- Each mistake from Sections 7.2 to 7.5 appears with its type, its location in the reader's schema and a short message:

| Problem | Type | Location | Message |
| --- | --- | --- | --- |
| `channel` added without a default | `READER_FIELD_MISSING_DEFAULT_VALUE` | `/fields/6` | `channel` |
| `EXPIRED` and `UNKNOWN` unknown to the reader | `MISSING_ENUM_SYMBOLS` | `/fields/1/type/symbols` | `[EXPIRED, UNKNOWN]` |
| New `ThirdPartyProvider` branch | `MISSING_UNION_BRANCH` | `/fields/2/type/2` | `reader union lacking writer type: RECORD` |
| `long` read as `int` | `TYPE_MISMATCH` | `/fields/0/type` | `reader type: INT not compatible with writer type: LONG` |
| Record renamed without an alias | `NAME_MISMATCH` | `/name` | `expected: com.javanibble.consent.Consent` |

- The checker reports every problem at once, where a reader stops at the first one it meets in the data.
- Compatibility has a direction: version 4 can read version 1, but version 1 can't read version 4.

### Section 7.7: Compatibility Policies

| Java class | Test class |
| --- | --- |
| [`ConsentSchemaPolicy`](src/main/java/com/javanibble/module_07/section_07/ConsentSchemaPolicy.java) | [`ConsentSchemaPolicyTest`](src/test/java/com/javanibble/module_07/section_07/ConsentSchemaPolicyTest.java) |

**The policy decides who upgrades first.** Backward means upgrade readers first, forward means writers first, full means either. `SchemaValidatorBuilder` checks the latest version or all of them.

| Policy | The new schema… | Upgrade first | `SchemaValidatorBuilder` |
| --- | --- | --- | --- |
| Backward | can read old data | Readers | `canReadStrategy()` |
| Forward | can be read by old readers | Writers | `canBeReadStrategy()` |
| Full | both | Either | `mutualReadStrategy()` |

Each policy checks the latest version only (`validateLatest()`) or every version (`validateAll()`, called *transitive* by schema registries).

**What the tests show**

The history is [`consent-1`](src/main/resources/schemas/policy/consent-1.avsc) then [`consent-2`](src/main/resources/schemas/policy/consent-2.avsc), which adds `channel` with a default and passes every policy. Three candidates for version 3 then give these results:

| Candidate | Backward | Backward transitive | Forward | Forward transitive | Full | Full transitive |
| --- | --- | --- | --- | --- | --- | --- |
| [Adds a required `region`](src/main/resources/schemas/policy/consent-3-adds-region.avsc) | ✗ | ✗ | ✓ | ✓ | ✗ | ✗ |
| [Drops `customerId`](src/main/resources/schemas/policy/consent-3-drops-customer.avsc) | ✓ | ✓ | ✗ | ✗ | ✗ | ✗ |
| [Makes `channel` required](src/main/resources/schemas/policy/consent-3-requires-channel.avsc) | ✓ | ✗ | ✓ | ✓ | ✓ | ✗ |

- The last candidate is the reason for transitive checks. It can read version 2 data, which always has a `channel`, but not version 1 data, which never has one.
- `SchemaValidator` expects the existing schemas newest first. `ConsentSchemaPolicy` takes them in release order and reverses them, and a test shows that the order changes the result.
- A rejection throws `SchemaValidationException`, whose message starts `Unable to read schema:` and names both schemas.
