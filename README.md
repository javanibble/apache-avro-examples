# Apache Avro Examples

[![Java 26](https://img.shields.io/badge/Java-26-blue)](https://openjdk.org/projects/jdk/26/)
[![Apache Avro 1.12.2](https://img.shields.io/badge/Avro-1.12.2-1E90FF)](https://avro.apache.org/blog/2026/08/12/avro-1.12.2/)
[![JUnit 6.1.3](https://img.shields.io/badge/JUnit-6.1.3-25A162)](https://docs.junit.org/6.1.3/)
[![Maven 3.9](https://img.shields.io/badge/Maven-3.9-C71A36)](https://maven.apache.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)

Learn Apache Avro by reading, running and changing real code. Avro is a data serialization system: data is described by a schema, written in a compact binary format, and read back with the same or a compatible schema. This repository is the code for the [Apache Avro Guides](https://www.javanibble.com/apache-avro-guides/).

Ten Maven modules and 55 sections take you from a first Avro schema to hardened, high-volume Java services. Every section has one Java class, one test class and one concept. Each module has its own small production domain from banking and identity, such as card payments, open banking consents and OAuth 2.0 token events. The modules share no code, so each one runs on its own.

## Table of Contents
- [Apache Avro Examples](#apache-avro-examples)
  - [Table of Contents](#table-of-contents)
  - [Getting Started](#getting-started)
    - [Prerequisites](#prerequisites)
    - [Build and Test](#build-and-test)
  - [How to Use This Repository](#how-to-use-this-repository)
  - [Course Modules](#course-modules)
  - [Project Layout](#project-layout)
    - [Trusted Packages](#trusted-packages)
  - [Running Tests](#running-tests)
  - [Technology Stack](#technology-stack)
  - [What Isn't Covered](#what-isnt-covered)
  - [Resources](#resources)
  - [License](#license)

## Getting Started

### Prerequisites

- **JDK 26 or later.** The build compiles with `--release 26`, so an older JDK fails even though Avro itself only needs Java 11.
- **Maven 3.9 or later.** The project has no Maven Wrapper, so Maven must be installed. It was tested with Maven 3.9.16.

### Build and Test

```bash
git clone https://github.com/javanibble/apache-avro-examples.git
cd apache-avro-examples
mvn test
```

The build should end with `BUILD SUCCESS`.

## How to Use This Repository

Beginners start at Module 1, intermediate readers at Module 4 and advanced readers at Module 8.

For each section:

1. Read the module's page in the [Apache Avro Guides](https://www.javanibble.com/apache-avro-guides/), which explains the concept.
2. Read the Java class, then run its test class with `mvn test` or from your IDE.
3. Change the schema or the code, predict what will happen, and read the output.

## Course Modules

| Module | Level | Topics | Practised on | Sections | Guide |
| --- | --- | --- | --- | --- | --- |
| [1. Foundations](module-01/) | Beginner | First schema, records, binary and JSON encoding, data files | Customer profile | 6 | [Read](https://www.javanibble.com/apache-avro-guides/avro-getting-started/) |
| [2. Schema Types](module-02/) | Beginner | Primitives, records, enums, arrays, maps, unions, fixed, names | Bank account | 7 | [Read](https://www.javanibble.com/apache-avro-guides/avro-schema-types/) |
| [3. Building and Validating](module-03/) | Beginner | `SchemaBuilder`, defaults, validating data and schemas, multi-file schemas | Card payment | 5 | [Read](https://www.javanibble.com/apache-avro-guides/avro-building-validating/) |
| [4. Code Generation](module-04/) | Intermediate | Maven plugin, specific records, generator options, Avro IDL | Payment initiation | 4 | [Read](https://www.javanibble.com/apache-avro-guides/avro-code-generation/) |
| [5. Reflection](module-05/) | Intermediate | Schemas from classes, annotations, custom encodings, choosing a data model | Audit event | 4 | [Read](https://www.javanibble.com/apache-avro-guides/avro-reflection/) |
| [6. Logical Types](module-06/) | Intermediate | Dates, money, timestamps, UUIDs, custom logical types | Account transaction | 6 | [Read](https://www.javanibble.com/apache-avro-guides/avro-logical-types/) |
| [7. Schema Evolution](module-07/) | Intermediate to Advanced | Schema resolution, defaults, aliases, promotion, compatibility checks | Open banking consent | 7 | [Read](https://www.javanibble.com/apache-avro-guides/avro-schema-evolution/) |
| [8. Container Files in Depth](module-08/) | Advanced | File anatomy, codecs, appending, splitting, recovery | Transaction ledger | 5 | [Read](https://www.javanibble.com/apache-avro-guides/avro-data-files/) |
| [9. Messaging and Kafka](module-09/) | Advanced | Fingerprints, single-object encoding, schema stores, Kafka, Schema Registry | Payment event | 5 | [Read](https://www.javanibble.com/apache-avro-guides/avro-kafka/) |
| [10. Security and Performance](module-10/) | Advanced | Trusted classes, decoding limits, masking, object reuse, sort order, regression tests | OAuth 2.0 token event | 6 | [Read](https://www.javanibble.com/apache-avro-guides/avro-security-and-performance/) |

## Project Layout

There is one Maven module per guide module. A section's class and its test share a package, `com.javanibble.module_NN.section_NN`.

```text
apache-avro-examples
├── pom.xml                                    parent POM
├── module-01
│   ├── pom.xml
│   ├── README.md
│   └── src
│       ├── main/java/com/javanibble/module_01/section_01/CustomerSchema.java
│       ├── main/resources/schemas/customer.avsc
│       └── test/java/com/javanibble/module_01/section_01/CustomerSchemaTest.java
├── module-04
│   └── src/main/avro/payment.avsc             compiled by avro-maven-plugin
└── module-10
```

Schemas read at runtime go in `src/main/resources/schemas`. Schemas that generate Java classes go in `src/main/avro`, with a domain namespace such as `com.javanibble.payments`. The `avro-maven-plugin` is configured once in the parent POM and switched on in Modules 4, 6, 9 and 10.

### Trusted Packages

Avro 1.12.2 refuses to load your own classes while decoding unless you trust them. Without this setting, reading into generated or reflected classes throws a `SecurityException`. The [parent POM](pom.xml) sets it for every module through Maven Surefire:

```xml
<systemPropertyVariables>
  <org.apache.avro.SERIALIZABLE_PACKAGES>com.javanibble</org.apache.avro.SERIALIZABLE_PACKAGES>
</systemPropertyVariables>
```

Section 4.2 introduces the setting and Section 10.1 explains it in full. The property is part of the Maven build, so a test run from your IDE only sees it if the IDE runs tests through Maven.

## Running Tests

Run these commands from the repository root.

| Goal | Command |
| --- | --- |
| Run everything | `mvn test` |
| Run one module | `mvn test -pl module-07` |
| Run one class | `mvn test -pl module-01 -Dtest=CustomerSchemaTest` |

## Technology Stack

| Tool | Version | Used for | Modules |
| --- | --- | --- | --- |
| JDK / Maven | 26 / 3.9 or later | Build | All |
| [JUnit Jupiter](https://junit.org/) / [Maven Surefire](https://maven.apache.org/surefire/maven-surefire-plugin/) | 6.1.3 / 3.5.5 | Writing and running tests | All |
| [`avro`](https://avro.apache.org/) | 1.12.2 | Serialization library | All |
| `avro-maven-plugin` | 1.12.2 | Generates Java classes from schemas and IDL | 4, 6, 9, 10 |
| `avro-idl` | 1.12.2 | Reads `.avdl` files at runtime | 4 |
| `snappy-java`, `xz`, `zstd-jni` | 1.1.10.8, 1.12, 1.5.7-12, matching Avro 1.12.2 | Optional compression codecs | 8 |
| `avro-tools` (`nodeps` jar) | 1.12.2 | The `repair` command | 8 |
| `kafka-clients`, `kafka-avro-serializer` | 4.4.0, 8.4.1; the serializer comes from [Confluent's Maven repository](https://packages.confluent.io/maven/) | Kafka and Schema Registry | 9 |

## What Isn't Covered

- Avro protocols and RPC, including the SASL profile
- MapReduce and the Trevni column format
- The Protobuf, Thrift and gRPC bridges
- Avro in languages other than Java

## Resources

| Source | Modules |
| --- | --- |
| [Getting Started (Java)](https://avro.apache.org/docs/1.12.0/getting-started-java/) | 1, 4 |
| [Avro Specification](https://avro.apache.org/docs/1.12.0/specification/) | 1–3, 6–10 |
| [IDL Language](https://avro.apache.org/docs/1.12.0/idl-language/) | 4 |
| [Java API](https://avro.apache.org/docs/1.12.0/api/java/) | All |
| [Avro 1.12.2 release notes](https://avro.apache.org/blog/2026/08/12/avro-1.12.2/) | 4, 10 |
| [Apache Avro Guides](https://www.javanibble.com/apache-avro-guides/) | All |
| [Avro 1.12.2 source code](https://github.com/apache/avro/tree/release-1.12.2/lang/java) | All |
| [Confluent Avro serializer](https://docs.confluent.io/platform/current/schema-registry/fundamentals/serdes-develop/serdes-avro.html) | 9 |
| [JUnit Guides](https://www.javanibble.com/junit-guides/) and [junit-examples](https://github.com/javanibble/junit-examples) | Structure and conventions |

## License

Released under the [MIT License](LICENSE).
