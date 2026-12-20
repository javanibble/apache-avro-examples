# Module 10: Security and Performance

**Advanced · OAuth 2.0 token event.** You will harden an Avro service against hostile input, then make it fast and keep it stable.

Read the guide: [Security and Performance in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-security-and-performance/)

## Table of Contents

- [Module 10: Security and Performance](#module-10-security-and-performance)
  - [Table of Contents](#table-of-contents)
  - [The Domain: an OAuth 2.0 Token Event](#the-domain-an-oauth-20-token-event)
  - [Decoding Limits in the POM](#decoding-limits-in-the-pom)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 10.1: Trusted Classes](#section-101-trusted-classes)
    - [Section 10.2: Decoding Limits](#section-102-decoding-limits)
    - [Section 10.3: Masking Sensitive Fields](#section-103-masking-sensitive-fields)
    - [Section 10.4: Reusing Objects](#section-104-reusing-objects)
    - [Section 10.5: Sort Order](#section-105-sort-order)
    - [Section 10.6: Regression Tests](#section-106-regression-tests)

## The Domain: an OAuth 2.0 Token Event

An authorization server records every token it issues, refreshes or revokes. The events carry credentials and personal data, arrive in large volumes and are kept for years, which makes them a good subject for security and performance work.

| Schema | Role | Used in |
| --- | --- | --- |
| [`token-event.avsc`](src/main/avro/token-event.avsc) | Version 2, the current version, generated into `com.javanibble.tokens.TokenEvent`. Marks `subject`, `accessToken` and `ipAddress` as `"sensitive": true` | All |
| [`token-event-v1.avsc`](src/main/resources/schemas/token-event-v1.avsc) | Version 1, without `ipAddress` and `attributes` | 10.6 |
| [`token-audit-key.avsc`](src/main/resources/schemas/token-audit-key.avsc) | A sort key: client ascending, issue time descending, event ID ignored | 10.5 |

The plugin generates `TokenEvent` with `stringType` set to `String`. [`TokenEvents`](src/main/java/com/javanibble/module_10/support/TokenEvents.java) in the `support` package creates a sample event and encodes events.

## Decoding Limits in the POM

Avro reads its decoding limits from system properties once, when the JVM first uses them, so they can't be changed by a test. The [module POM](pom.xml) sets them for the whole test JVM:

| System property | Value here | Avro's default |
| --- | --- | --- |
| `org.apache.avro.limits.string.maxLength` | 4,096 bytes | About 2 GB |
| `org.apache.avro.limits.bytes.maxLength` | 4,096 bytes | About 2 GB |
| `org.apache.avro.limits.collectionItems.maxLength` | 1,000 items | About 2 billion |
| `org.apache.avro.limits.decompress.maxLength` | 1 MiB | 200 MiB, or a quarter of the heap if smaller |

In production, pass the same properties to the JVM, for example as `-Dorg.apache.avro.limits.string.maxLength=4096`.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-10` | 52 tests pass |
| Run one section's test class | `mvn test -pl module-10 -Dtest=TrustedClassPolicyTest` | 9 tests pass |
| Write missing sample files | `mvn -pl module-10 compile exec:java -Dexec.mainClass=com.javanibble.module_10.section_06.TokenEventSamples -Dexec.args=module-10/src/test/resources/samples` | Writes only the samples that don't exist yet |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_10.section_NN`.

### Section 10.1: Trusted Classes

| Java class | Test class |
| --- | --- |
| [`TrustedClassPolicy`](src/main/java/com/javanibble/module_10/section_01/TrustedClassPolicy.java) | [`TrustedClassPolicyTest`](src/test/java/com/javanibble/module_10/section_01/TrustedClassPolicyTest.java) |

**A schema can name a class to load.** An attacker's schema could name a dangerous one. `ClassSecurityValidator` allows only listed classes; setting the trusted packages to `*` removes that protection.

With the specific and reflect data models, a string field such as `{"type": "string", "java-class": "java.io.File"}` makes the reader call `new File(value)`. When the schema comes with the data, as in a container file's header, the attacker chooses the class. The test class [`CountingGadget`](src/test/java/com/javanibble/module_10/section_01/CountingGadget.java) stands in for a dangerous class: its constructor counts how often a schema made Avro create it.

**What the tests show**

- `java.io.File` is refused: `Forbidden java.io.File! This class is not trusted…`.
- With a policy that trusts every class, which is what `SERIALIZABLE_PACKAGES=*` amounts to, the same data creates a `File`.
- The generic reader never loads classes: it reads the field as a `Utf8`.
- Trusting a package trusts every class in it. The parent POM trusts `com.javanibble`, so a schema can make Avro create `CountingGadget`.
- A list of exact classes refuses the gadget before its constructor runs, and still reads the token events.
- Every generated class needs trust, including enums: trusting `TokenEvent` alone fails on `TokenAction`.
- Avro's built-in list trusts only basic Java types such as `String` and `BigDecimal`.

The validator is global to the JVM. `TrustedClassPolicy.withPolicy` replaces it for one action and then restores it, and every read uses a new `SpecificData`, because the shared instance caches the classes it resolves.

### Section 10.2: Decoding Limits

| Java class | Test class |
| --- | --- |
| [`LimitedTokenEventReader`](src/main/java/com/javanibble/module_10/section_02/LimitedTokenEventReader.java) | [`LimitedTokenEventReaderTest`](src/test/java/com/javanibble/module_10/section_02/LimitedTokenEventReaderTest.java) |

**Never trust a length in the input.** A few bytes can claim a huge string or array. The `org.apache.avro.limits.*` properties cap bytes, strings, collections and decompressed blocks. Set them in this module's POM, as Avro reads them once.

Even without limits, Avro 1.12.2 refuses a length longer than the remaining input (`EOFException: Attempted to read 1073741823 bytes, but only 1 bytes are available`). The limits go further: they cap what any input may make the reader allocate, however much of it really arrives.

**What the tests show**

- The limits are the ones set in the POM, and the reader refuses to start if one is missing.
- A 5-byte input that claims a 1 GiB string is rejected at once: `String length 1073741823 exceeds maximum allowed`.
- A string of exactly 4,096 bytes is read. One of 5,000 bytes, all present, is rejected.
- Writers aren't limited, so a service can write an event that it can't read back.
- An array of 1,001 scopes is rejected: `Collection length 1001 exceeds the maximum allowed of 1000`.
- A decompression bomb is rejected: 10,000 events in one deflate block take under 100 KB on disk but more than 1 MiB once decompressed. The same events in 64 KB blocks read normally.

### Section 10.3: Masking Sensitive Fields

| Java class | Test class |
| --- | --- |
| [`TokenEventMasker`](src/main/java/com/javanibble/module_10/section_03/TokenEventMasker.java) | [`TokenEventMaskerTest`](src/test/java/com/javanibble/module_10/section_03/TokenEventMaskerTest.java) |

**Schemas can carry your own metadata.** Mark a field with `"sensitive": true`, then mask it before logging. A record's `toString()` prints every value.

**What the tests show**

- `toString()` on a token event prints the bearer token.
- The schema marks `subject`, `accessToken` and `ipAddress`. The property survives code generation, and `getObjectProp` returns it as the JSON boolean `true`.
- The log string replaces every sensitive value with `****` and keeps the others.
- Masking works on a copy and leaves the event unchanged. A missing optional value stays `null`.
- `"sensitive": "true"`, a string rather than a boolean, isn't treated as sensitive. Write the boolean.

### Section 10.4: Reusing Objects

| Java class | Test class |
| --- | --- |
| [`ReusableTokenEventCodec`](src/main/java/com/javanibble/module_10/section_04/ReusableTokenEventCodec.java) | [`ReusableTokenEventCodecTest`](src/test/java/com/javanibble/module_10/section_04/ReusableTokenEventCodecTest.java) |

**Reuse saves memory allocation.** Encoders, decoders and records can be passed back in. The risk is holding a record that the next read overwrites, or sharing an encoder between threads.

**What the tests show**

- The factories return the encoder and decoder passed in, reconfigured.
- `decode` returns the same `TokenEvent` every time, and reuses its `scopes` array too.
- A caller that holds on to the result sees it change on the next read. A copy made with `TokenEvent.newBuilder(event).build()` keeps its value.
- Over 20,000 reads, reusing allocates less memory than decoding into new objects. The test measures this with the JDK's per-thread allocation counter. In one run the saving was about a fifth.
- One codec per thread, through a `ThreadLocal`, gives correct results across 200 virtual threads.

### Section 10.5: Sort Order

| Java class | Test class |
| --- | --- |
| [`TokenEventSorter`](src/main/java/com/javanibble/module_10/section_05/TokenEventSorter.java) | [`TokenEventSorterTest`](src/test/java/com/javanibble/module_10/section_05/TokenEventSorterTest.java) |

**Avro can compare encoded data.** `BinaryData.compare` orders records without decoding them into objects. A field's `order` can be `ascending`, `descending` or `ignore`; ignored fields do not count in `equals` either.

**What the tests show**

- Encoded audit keys sort by client, then newest first.
- Keys that differ only in the ignored event ID compare as equal, and are also `equals` with the same `hashCode`.
- Comparing encoded bytes gives the same result as comparing the decoded records.
- Strings compare by their UTF-8 bytes, so `Zeta` sorts before `alpha`.
- Maps can't be compared: `compareTo` on two equal token events reaches the `attributes` map and throws `Can't compare maps!`. `equals` still works.

### Section 10.6: Regression Tests

| Java class | Test class |
| --- | --- |
| [`TokenEventSamples`](src/main/java/com/javanibble/module_10/section_06/TokenEventSamples.java) | [`TokenEventSamplesTest`](src/test/java/com/javanibble/module_10/section_06/TokenEventSamplesTest.java) |

**Old files are your best tests.** Keep a sample file for each schema version and read them all in every build. Seeded `RandomData` adds repeatable edge cases.

[`src/test/resources/samples`](src/test/resources/samples) holds one container file per schema version, each with 25 events from `RandomData` and a fixed seed. `TokenEventSamples.SAMPLES` lists them. They are committed, and never changed.

**What the tests show**

- Every sample reads with the current code, and version 1 samples get the new fields' defaults.
- Each sample still holds exactly the records its seed generates, so the file hasn't changed and still decodes the same way.
- Each sample was written with the schema `SAMPLES` says.
- The current schema has a sample. This test fails as soon as the schema changes, until a new sample is added.
- Every file in the directory is listed in `SAMPLES`, and the reverse.
- The same seed gives the same records, and another seed gives others.
- Random data covers edge cases: both branches of the `ipAddress` union, and timestamps before 1970.
- `main` writes missing samples only and never overwrites an existing one.

When the schema changes, add a `Sample` to `SAMPLES` with a new file name and seed, then run the command from [Running the Module](#running-the-module).
