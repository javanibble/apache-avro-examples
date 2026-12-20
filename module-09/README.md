# Module 9: Messaging and Kafka

**Advanced · Payment event.** You will send single Avro messages that readers can decode without receiving the whole schema.

Read the guide: [Apache Avro Messaging With Kafka](https://www.javanibble.com/apache-avro-guides/avro-kafka/)

## Table of Contents

- [Module 9: Messaging and Kafka](#module-9-messaging-and-kafka)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Payment Event](#the-domain-a-payment-event)
  - [Dependencies](#dependencies)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 9.1: Canonical Form and Fingerprints](#section-91-canonical-form-and-fingerprints)
    - [Section 9.2: Single-Object Encoding](#section-92-single-object-encoding)
    - [Section 9.3: Schema Stores](#section-93-schema-stores)
    - [Section 9.4: A Kafka Serializer](#section-94-a-kafka-serializer)
    - [Section 9.5: Schema Registry](#section-95-schema-registry)

## The Domain: a Payment Event

A payment event records one step in a payment's life: `INITIATED`, `AUTHORISED`, `SETTLED` or `REJECTED`. Events travel one by one between services, so each message has to say which schema wrote it.

| Schema | Role | Used in |
| --- | --- | --- |
| [`payment-event.avsc`](src/main/avro/payment-event.avsc) | Version 2, the current version, generated into `com.javanibble.payments.PaymentEvent` | All |
| [`payment-event-v1.avsc`](src/main/resources/schemas/payment-event-v1.avsc) | Version 1, without `reason`, which older producers still write | 9.2 to 9.5 |
| [`fingerprints/payment-event-annotated.avsc`](src/main/resources/schemas/fingerprints/payment-event-annotated.avsc) | Version 2 with more docs, aliases and a default | 9.1, 9.3 |
| [`fingerprints/payment-event-micros.avsc`](src/main/resources/schemas/fingerprints/payment-event-micros.avsc) | Version 2 with `occurredAt` in microseconds | 9.1 |
| [`fingerprints/payment-event-reordered.avsc`](src/main/resources/schemas/fingerprints/payment-event-reordered.avsc) | Version 2 with two fields swapped | 9.1 |

The plugin generates `PaymentEvent` with `stringType` set to `String`. [`PaymentEvents`](src/main/java/com/javanibble/module_09/support/PaymentEvents.java) in the `support` package creates sample events of both versions.

## Dependencies

| Dependency | Version | Why |
| --- | --- | --- |
| `org.apache.kafka:kafka-clients` | 4.4.0 | `Serializer`, `Deserializer`, `MockProducer` and `MockConsumer` (Section 9.4) |
| `io.confluent:kafka-avro-serializer` | 8.4.1 | `KafkaAvroSerializer`, `KafkaAvroDeserializer` and the mock Schema Registry (Section 9.5) |

Confluent Platform 8.4 is built on Kafka 4.4. Confluent's artifacts aren't in Maven Central, so the [module POM](pom.xml) adds Confluent's repository. Every module depends on Avro directly, so Avro stays at 1.12.2, whichever version Confluent's libraries ask for.

Confluent's libraries use Guava, which calls `sun.misc.Unsafe`. From JDK 24, that prints a warning unless the JVM allows it, so Surefire runs with `--sun-misc-unsafe-memory-access=allow`.

The tests need no Kafka broker, no Schema Registry and no Docker.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-09` | 39 tests pass |
| Run one section's test class | `mvn test -pl module-09 -Dtest=SchemaFingerprintsTest` | 10 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_09.section_NN`. Later sections build on earlier ones: the serde in 9.4 uses the encoding from 9.2 and the store from 9.3.

### Section 9.1: Canonical Form and Fingerprints

| Java class | Test class |
| --- | --- |
| [`SchemaFingerprints`](src/main/java/com/javanibble/module_09/section_01/SchemaFingerprints.java) | [`SchemaFingerprintsTest`](src/test/java/com/javanibble/module_09/section_01/SchemaFingerprintsTest.java) |

**A fingerprint identifies a schema.** `SchemaNormalization` strips docs, defaults, aliases and logical types, then hashes the rest. Two schemas that differ only in a default share a fingerprint.

**What the tests show**

- The Parsing Canonical Form keeps only what decides how bytes are read. It removes `doc`, `default` and `logicalType`, and also the `avro.java.string` properties that `stringType` adds to the generated schema.
- Names become full names, and a primitive's canonical form is just its name, such as `"int"`.
- Docs, aliases and defaults don't change the fingerprint. Field order and a new version do.
- Changing a logical type doesn't change the fingerprint either. That's a trap: `occurredAt` in microseconds would be read as milliseconds.
- The CRC-64-AVRO fingerprint of the payment event is always `0x1c0675421c21a178`, on every machine and in every language. `MD5` and `SHA-256` fingerprints are also available.

### Section 9.2: Single-Object Encoding

| Java class | Test class |
| --- | --- |
| [`PaymentEventMessageCodec`](src/main/java/com/javanibble/module_09/section_02/PaymentEventMessageCodec.java) | [`PaymentEventMessageCodecTest`](src/test/java/com/javanibble/module_09/section_02/PaymentEventMessageCodecTest.java) |

**Ten bytes replace the schema.** Each message starts with `C3 01` and an 8-byte CRC-64-AVRO fingerprint.

```text
C3 01 | 78 a1 21 1c 42 75 06 1c | plain Avro binary (23 bytes for the sample event)
marker  fingerprint, little-endian
```

**What the tests show**

- Every message starts with `C3 01`, then the schema's fingerprint, written little-endian.
- The rest of the message is the plain binary encoding: the header adds exactly 10 bytes.
- Events round-trip through the generated class's encoder and decoder.
- A generic record with the same schema produces exactly the same message.
- Other bytes fail on the marker: `Unrecognized header bytes: 0x00 0x01`. A message shorter than the header fails with `Not enough header bytes`.
- A version 1 message has another fingerprint, which the decoder doesn't know: `MissingSchemaException: Cannot resolve schema for fingerprint: …`.

### Section 9.3: Schema Stores

| Java class | Test class |
| --- | --- |
| [`VersionedSchemaStore`](src/main/java/com/javanibble/module_09/section_03/VersionedSchemaStore.java) | [`VersionedSchemaStoreTest`](src/test/java/com/javanibble/module_09/section_03/VersionedSchemaStoreTest.java) |

**Readers look up the writer's schema.** `BinaryMessageDecoder` asks a `SchemaStore` for the fingerprint and throws `MissingSchemaException` if it is unknown.

**What the tests show**

- The store finds schemas by fingerprint and returns `null` for unknown ones.
- With version 1 in the store, a version 1 message is read into the current `PaymentEvent`, and the missing `reason` takes its default, as in Module 7.
- Without it, the decoder reports the unknown fingerprint.
- A decoder always knows its own schema, even with an empty store.
- Schemas with the same canonical form share one entry.
- The store only supplies the writer's schema. If that schema can't be resolved against the reader's, decoding still fails with `AvroTypeException`.

### Section 9.4: A Kafka Serializer

| Java class | Test class |
| --- | --- |
| [`PaymentEventSerde`](src/main/java/com/javanibble/module_09/section_04/PaymentEventSerde.java) | [`PaymentEventSerdeTest`](src/test/java/com/javanibble/module_09/section_04/PaymentEventSerdeTest.java) |

**Kafka sees only bytes.** Implement `Serializer` and `Deserializer` with the codec from 9.2, then test them with `MockProducer` and no broker.

`PaymentEventSerde` implements Kafka's `Serde`, which pairs a `Serializer` and a `Deserializer`. It writes single-object messages and reads every version known to a `VersionedSchemaStore`.

**What the tests show**

- Values are written as single-object messages and read back.
- A `null` value, a tombstone in a compacted topic, stays `null` both ways.
- `MockProducer` runs the serializer on every send. The serializer runs on the caller's thread, so a serialization failure is thrown by `send()` itself, not reported through the returned `Future`, and nothing is recorded.
- A `MockConsumer` with a version 1 message and a version 2 message gives two current `PaymentEvent`s.
- Bytes the deserializer can't read become Kafka's `SerializationException`, with the Avro exception as its cause, so consumers can recognise and handle them.

### Section 9.5: Schema Registry

| Java class | Test class |
| --- | --- |
| [`RegistryPaymentPublisher`](src/main/java/com/javanibble/module_09/section_05/RegistryPaymentPublisher.java) | [`RegistryPaymentPublisherTest`](src/test/java/com/javanibble/module_09/section_05/RegistryPaymentPublisherTest.java) |

**A registry enforces the contract.** Confluent's default format is a zero byte, a 4-byte schema ID, then the data. It is not compatible with 9.2. A `mock://` URL keeps the tests free of Docker.

```text
00 | 00 00 00 01 | plain Avro binary
     schema ID, big-endian
```

| | Single-object encoding (9.2) | Confluent format (9.5) |
| --- | --- | --- |
| Header | `C3 01` and an 8-byte fingerprint | `00` and a 4-byte ID |
| Size of the header | 10 bytes | 5 bytes |
| The writer's schema comes from | Any `SchemaStore` | The Schema Registry |
| Who checks compatibility | You, as in Module 7.6 | The registry, against the subject's policy |

**What the tests show**

- A message is `00`, the schema's ID, then the same plain binary encoding as in 9.2: 5 bytes smaller than a single-object message.
- The schema is registered under the subject `payment-events-value`: the topic name plus `-value`.
- `RegistryPaymentPublisher` turns off automatic registration. Publishing before the schema is registered fails in `send()` with `Subject Not Found; error code: 40401`.
- With `specific.avro.reader`, the deserializer returns `PaymentEvent`s. Without it, it returns `GenericRecord`s.
- Registering version 1 and then version 2 gives two versions with different IDs.
- An incompatible version is rejected with `TYPE_MISMATCH`, and the subject keeps a single version.
- The formats don't mix: 9.2's decoder rejects registry bytes with `BadHeaderException`, and the registry deserializer rejects single-object bytes with `Unknown magic byte!`.

The mock registry doesn't check compatibility when a schema is registered: it accepts an incompatible version silently. `RegistryPaymentPublisher.register` therefore asks the registry with `testCompatibilityVerbose` before registering. Against a real registry, you would rely on the registry's own check, which rejects an incompatible schema.

`KafkaAvroSerializer` checks the generated class against Avro's trusted classes even when writing, and without `com.javanibble` in the list it fails with `SecurityException: Forbidden com.javanibble.payments.PaymentEvent!` (Module 4.2). The parent POM sets this for every module.
