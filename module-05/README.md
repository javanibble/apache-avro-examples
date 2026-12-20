# Module 5: Reflection

**Intermediate · Audit event.** You will serialize existing Java classes and compare Avro's three data models.

Read the guide: [Reflection in Apache Avro](https://www.javanibble.com/apache-avro-guides/avro-reflection/)

## Table of Contents

- [Module 5: Reflection](#module-5-reflection)
  - [Table of Contents](#table-of-contents)
  - [The Domain: an Audit Trail](#the-domain-an-audit-trail)
  - [Trusting java.util.List](#trusting-javautillist)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 5.1: Schemas from Java Classes](#section-51-schemas-from-java-classes)
    - [Section 5.2: Reflect Annotations](#section-52-reflect-annotations)
    - [Section 5.3: Java Records and Custom Encodings](#section-53-java-records-and-custom-encodings)
    - [Section 5.4: Choosing a Data Model](#section-54-choosing-a-data-model)

## The Domain: an Audit Trail

Reflection serializes classes that already exist, so this module starts from ordinary Java classes in [`com.javanibble.audit`](src/main/java/com/javanibble/audit), not from schemas.

| Class | Kind | Used in |
| --- | --- | --- |
| [`AuditEvent`](src/main/java/com/javanibble/audit/AuditEvent.java) | A plain class with private fields, a no-argument constructor and a `List<String>` | 5.1, 5.4 |
| [`AuditAction`](src/main/java/com/javanibble/audit/AuditAction.java) | A Java enum: `LOGIN`, `LOGOUT`, `VIEW_ACCOUNT`, `CHANGE_LIMIT` | All |
| [`Actor`](src/main/java/com/javanibble/audit/Actor.java) | A Java record: `userId`, `role`, `ipAddress` | 5.3 |
| [`SessionEvent`](src/main/java/com/javanibble/audit/SessionEvent.java) | A plain class whose `actor` field uses `ActorEncoding` | 5.3 |
| [`AuditEventRecord`](src/main/java/com/javanibble/audit/AuditEventRecord.java) | A specific record, written by hand | 5.4 |

The module has no code generation. For Section 5.4, `AuditEventRecord` is a hand-written version of what the plugin generated in Module 4, reduced to what the specific data model needs: a no-argument constructor, `getSchema()`, `get(int)` and `put(int, Object)`. Its schema is [`audit-event.avsc`](src/main/resources/schemas/audit-event.avsc).

## Trusting java.util.List

When reflection meets a `List` field, it records the Java type in the schema as `"java-class": "java.util.List"`, and the reader loads that class to create the list. Avro 1.12.2 doesn't trust any `java.util` class by default, so reading an `AuditEvent` would throw `SecurityException: Forbidden java.util.List!`, even though the parent POM trusts `com.javanibble`.

The [module POM](pom.xml) adds the one class it needs:

```xml
<org.apache.avro.SERIALIZABLE_CLASSES>java.util.List</org.apache.avro.SERIALIZABLE_CLASSES>
```

This shows why Section 10.1 matters: here a *schema* names a class for the reader to load.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-05` | 39 tests pass |
| Run one section's test class | `mvn test -pl module-05 -Dtest=AuditEventReflectCodecTest` | 13 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_05.section_NN`.

### Section 5.1: Schemas from Java Classes

| Java class | Test class |
| --- | --- |
| [`AuditEventReflectCodec`](src/main/java/com/javanibble/module_05/section_01/AuditEventReflectCodec.java) | [`AuditEventReflectCodecTest`](src/test/java/com/javanibble/module_05/section_01/AuditEventReflectCodecTest.java) |

**The class can define the schema.** `ReflectData` derives a schema from a class's fields. Reading needs a no-argument constructor.

**What the tests show**

- The schema takes its name and namespace from the class and its package.
- **Fields are in alphabetical order, not declaration order.** The bytes follow the same order.
- `static` and `transient` fields are left out, so a transient cache starts empty after reading.
- Java types map to Avro types: an enum to an enum, `String` to `string`, `List` to an array.
- Every reflected field is required, and a `null` throws `NullPointerException` when writing. `ReflectData.AllowNull` makes every object field optional instead.
- Reflection reads strings as `String`, not `Utf8`, and sets private fields directly, without setters.
- A class without a no-argument constructor can be written but not read: `NoSuchMethodException: …<init>()`.
- A `List` field adds `"java-class": "java.util.List"`, which Avro's default trust list rejects.

### Section 5.2: Reflect Annotations

| Java class | Test class |
| --- | --- |
| [`AnnotatedAuditEvent`](src/main/java/com/javanibble/module_05/section_02/AnnotatedAuditEvent.java) | [`AnnotatedAuditEventTest`](src/test/java/com/javanibble/module_05/section_02/AnnotatedAuditEventTest.java) |

**Annotations fill the gaps.** Reflected fields are non-null by default. `@Nullable`, `@AvroName`, `@AvroDefault`, `@AvroDoc` and `@AvroIgnore` adjust the schema.

Here the Java class *is* the section's subject: each field carries one annotation.

| Annotation | Field | Effect on the schema |
| --- | --- | --- |
| `@AvroDoc` | The class, `eventId`, `failureReason` | Adds `doc` |
| `@AvroName("occurred_at")` | `occurredAtEpochMillis` | Renames the field |
| `@AvroAlias(alias = "userId")` | `actorId` | Records an old name, for Module 7.3 |
| `@Nullable` | `failureReason`, `ipAddress` | Makes the type `["null", "string"]` with a `null` default |
| `@AvroDefault("\"web\"")` | `channel` | Adds the default `"web"`; the value is JSON, so a string needs quotes |
| `@AvroMeta(key = "sensitive", value = "true")` | `ipAddress` | Adds a custom property, for Module 10.3 |
| `@AvroIgnore` | `sessionToken` | Leaves the field out |

**What the tests show**

- Each annotation's effect, one test per annotation.
- A round trip keeps everything except the ignored `sessionToken`, which comes back `null`.
- `@AvroDefault` doesn't allow `null` when writing: as in Module 3.2, the writer doesn't use defaults.
- `@AvroMeta` values are always strings: `"sensitive": "true"`, not the JSON boolean `true`.
- A type from another package, `AuditAction`, keeps its own namespace.

### Section 5.3: Java Records and Custom Encodings

| Java class | Test class |
| --- | --- |
| [`ActorEncoding`](src/main/java/com/javanibble/module_05/section_03/ActorEncoding.java) | [`ActorEncodingTest`](src/test/java/com/javanibble/module_05/section_03/ActorEncodingTest.java) |

**Java records need help.** Reflection sets fields after construction, which records do not allow. A `CustomEncoding` attached with `@AvroEncode` reads and writes a record component yourself.

**What the tests show**

- Plain reflection derives a schema for the `Actor` record and makes every component required. It can't write a `null` `ipAddress`, and it can't read a record back: `NoSuchMethodException: com.javanibble.audit.Actor.<init>()`.
- `SessionEvent.actor` uses `@AvroEncode(using = ActorEncoding.class)`, so the field's schema is the encoding's schema, with an optional `ipAddress`.
- `SessionEvent` round-trips, with or without an IP address. The encoding reads all the components first, then calls the record's constructor.
- The bytes are exactly what the encoding's schema describes, so a generic reader can decode them without `ActorEncoding`.

The encoding's `write` and `read` methods must follow its schema's field order exactly. Nothing checks that for you, apart from tests like these.

### Section 5.4: Choosing a Data Model

| Java class | Test class |
| --- | --- |
| [`AuditEventModels`](src/main/java/com/javanibble/module_05/section_04/AuditEventModels.java) | [`AuditEventModelsTest`](src/test/java/com/javanibble/module_05/section_04/AuditEventModelsTest.java) |

**Three models, one format.** Generic, specific and reflect write identical bytes for the same schema. Choose generic for unknown schemas, specific for shared contracts, reflect for existing classes.

| Model | Java type here | Schema comes from | Choose it for |
| --- | --- | --- | --- |
| Generic | `GenericRecord` | A schema at runtime | Schemas unknown at compile time: tools, routers, registries |
| Specific | `AuditEventRecord` | The schema compiled into the class | Shared contracts, where the schema is the source of truth |
| Reflect | `AuditEvent` | The Java class | Existing classes you can't or won't change |

**What the tests show**

- All three models write the same 32 bytes for the same event.
- The schemas have the same fields in the same order, but different record names. Names are never written, so the bytes are still equal.
- Each model reads the others' bytes, and each gives its own Java types: an `EnumSymbol` for generic, `AuditAction` for specific and reflect.
- A specific record is also a `GenericRecord`.

`audit-event.avsc` lists its fields alphabetically on purpose. If it used `AuditEvent`'s declaration order, the reflect bytes would differ, which is the risk to remember when mixing reflection with schema files.
