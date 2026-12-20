# Module 8: Container Files in Depth

**Advanced · Transaction ledger.** You will look inside Avro files, then compress, merge, split and repair them.

Read the guide: [Avro Data Files](https://www.javanibble.com/apache-avro-guides/avro-data-files/)

## Table of Contents

- [Module 8: Container Files in Depth](#module-8-container-files-in-depth)
  - [Table of Contents](#table-of-contents)
  - [The Domain: a Transaction Ledger](#the-domain-a-transaction-ledger)
  - [Dependencies](#dependencies)
  - [Running the Module](#running-the-module)
  - [Sections](#sections)
    - [Section 8.1: File Anatomy](#section-81-file-anatomy)
    - [Section 8.2: Compression Codecs](#section-82-compression-codecs)
    - [Section 8.3: Appending and Merging](#section-83-appending-and-merging)
    - [Section 8.4: Seeking and Splitting](#section-84-seeking-and-splitting)
    - [Section 8.5: Damaged Files](#section-85-damaged-files)

## The Domain: a Transaction Ledger

A bank's ledger is a long, append-only list of postings, the kind of data container files are made for. Every section works with files of [`LedgerEntry`](src/main/resources/schemas/ledger-entry.avsc) records: `entryId`, `accountId`, `amountInCents`, `currency`, `description` and `bookedAt`.

[`Ledger`](src/main/java/com/javanibble/module_08/support/Ledger.java) in the `support` package generates entries and writes and reads ledger files. Each entry is generated from its `entryId`, which counts up from 0, so a test can tell whether any entry was lost or read twice just by checking the IDs.

Most tests write 1,000 entries with a sync interval of 2,048 bytes, which gives 24 blocks of about 40 entries. With Avro's default interval of 64,000 bytes, the same entries fit into one block. Every file is written to a JUnit `@TempDir`.

## Dependencies

The [module POM](pom.xml) adds:

| Dependency | Why |
| --- | --- |
| `snappy-java`, `xz`, `zstd-jni` | Codecs that Avro supports but doesn't bring in itself (Section 8.2) |
| `avro-tools`, `nodeps` jar, test scope | The `repair` command, compared with `LedgerRecovery` (Section 8.5) |

The default `avro-tools` jar is 73 MB and bundles its own copies of Avro, Hadoop, Jackson and more, which would end up on the test classpath. The `nodeps` jar holds only the tool classes, and an exclusion keeps their dependencies out. The `repair` command needs only Avro itself.

Snappy and Zstandard load native libraries, so Surefire runs with `--enable-native-access=ALL-UNNAMED`. Without it, the JDK prints a "restricted method" warning.

## Running the Module

Run these commands from the repository root.

| Goal | Command | Result |
| --- | --- | --- |
| Run the module | `mvn test -pl module-08` | 61 tests pass |
| Run one section's test class | `mvn test -pl module-08 -Dtest=LedgerFileInspectorTest` | 11 tests pass |

## Sections

Each section has one Java class and one test class, which share the package `com.javanibble.module_08.section_NN`. Later sections' tests use `LedgerFileInspector` from Section 8.1 to find blocks.

### Section 8.1: File Anatomy

| Java class | Test class |
| --- | --- |
| [`LedgerFileInspector`](src/main/java/com/javanibble/module_08/section_01/LedgerFileInspector.java) | [`LedgerFileInspectorTest`](src/test/java/com/javanibble/module_08/section_01/LedgerFileInspectorTest.java) |

**A file is a header followed by blocks.** The header holds the magic bytes `Obj` and 1, the metadata and a 16-byte sync marker. The marker ends every block.

```text
header: 'O' 'b' 'j' 1 | metadata map | 16-byte sync marker
block:  record count  | size in bytes | records (perhaps compressed) | sync marker
block:  ...
```

`LedgerFileInspector` reads this structure by hand, without Avro's file classes, to show there's nothing more to it.

**What the tests show**

- Every file starts with `4f 62 6a 01`.
- The metadata holds `avro.schema`, `avro.codec` and the writer's own entries, such as `ledger.source`. The schema in the header parses back to the ledger schema.
- The sync marker is 16 random bytes, different for every file, and it ends every block.
- The header and the blocks fill the whole file with no gaps. An empty ledger is just a header, of 592 bytes here.
- The sync interval sets the block size. A block closes once its data reaches the interval, so every block except the last is at least that big.
- `DataFileReader.previousSync()` points to the same place the inspector finds for the first block.
- Counts and sizes are zig-zag varints, as in Module 1.4.

### Section 8.2: Compression Codecs

| Java class | Test class |
| --- | --- |
| [`LedgerCompression`](src/main/java/com/javanibble/module_08/section_02/LedgerCompression.java) | [`LedgerCompressionTest`](src/test/java/com/javanibble/module_08/section_02/LedgerCompressionTest.java) |

**Each block is compressed separately.** Compare `null`, `deflate`, `bzip2`, `snappy`, `xz` and `zstandard`. The last three need an extra dependency.

For 1,000 ledger entries in one block, one run gave these file sizes:

| Codec | Library | Size in bytes |
| --- | --- | --- |
| `null` | None | 49,268 |
| `deflate` | The JDK | 10,589 |
| `bzip2` | Commons Compress, already a dependency of Avro | 9,060 |
| `snappy` | `snappy-java` | 18,116 |
| `xz` | `xz` | 7,914 |
| `zstandard` | `zstd-jni` | 11,061 |

Size isn't the only measure: Snappy and Zstandard are built for speed, and xz for size. These sizes aren't asserted exactly, because a library upgrade may change them; the tests compare sizes instead.

**What the tests show**

- Every codec reads back all 1,000 entries, and every codec at least halves the file.
- The codec is named in the header, so a reader needs no setting of its own.
- The header is never compressed: even a Zstandard file starts with `Obj` 1 and a readable schema.
- Small blocks compress badly, because each block starts compressing from scratch. With 256-byte blocks, `deflate` produces 35,427 bytes instead of 10,589.
- `deflateCodec(9)` makes a smaller file than `deflateCodec(1)`.
- An unknown codec is rejected: `Unrecognized codec: lz4`.
- The optional codecs' libraries are on the classpath. Without them, Avro reports `Unrecognized codec: snappy`, and `xz` and `zstandard` throw `NoClassDefFoundError`.

### Section 8.3: Appending and Merging

| Java class | Test class |
| --- | --- |
| [`LedgerMerger`](src/main/java/com/javanibble/module_08/section_03/LedgerMerger.java) | [`LedgerMergerTest`](src/test/java/com/javanibble/module_08/section_03/LedgerMergerTest.java) |

**Files can grow without rewriting.** `appendTo` keeps the file's schema and codec. `appendAllFrom` copies whole blocks, but only between files with equal schemas.

**What the tests show**

- `append` adds entries after the existing ones, and the bytes already in the file don't change.
- An appended file keeps its codec and sync marker. A codec set on the writer before `appendTo` is ignored.
- `merge` keeps the order of its input files.
- With the same codec, blocks are copied as they are: the merged file has the same blocks, with the same compressed sizes, as its inputs.
- With different codecs, blocks are decompressed and recompressed: `deflate` and `snappy` inputs merge into a `zstandard` file.
- Merging fails if the schemas differ, even by a field with a default: `Schema from file … does not match`.
- Documentation isn't part of schema equality, so files whose schemas differ only in `doc` can be merged.

### Section 8.4: Seeking and Splitting

| Java class | Test class |
| --- | --- |
| [`LedgerSplitReader`](src/main/java/com/javanibble/module_08/section_04/LedgerSplitReader.java) | [`LedgerSplitReaderTest`](src/test/java/com/javanibble/module_08/section_04/LedgerSplitReaderTest.java) |

**Sync markers allow parallel reads.** Each worker calls `sync(start)` and stops at `pastSync(end)`, so every record is read exactly once.

The file is cut into equal byte ranges, called splits, without looking at its contents. `sync(start)` searches forward for the next sync marker, and `pastSync(end)` is true once the current block's marker starts at or after `end`. A block therefore belongs to exactly one split: the one in which the sync marker before it starts. `readInParallel` runs one reader per split on virtual threads. Hadoop and Spark read Avro files the same way.

**What the tests show**

- With 1, 2, 3, 7, 16 or 100 workers, every entry is read exactly once.
- Each split reads whole blocks, never starting in the middle of one.
- Starting one byte into a block skips all of that block.
- The first block belongs to a split only if the split contains the start of the header's sync marker. Ending the split one byte earlier leaves it empty.
- With more splits than blocks, some splits are empty, and exactly one split reads each block.

### Section 8.5: Damaged Files

| Java class | Test class |
| --- | --- |
| [`LedgerRecovery`](src/main/java/com/javanibble/module_08/section_05/LedgerRecovery.java) | [`LedgerRecoveryTest`](src/test/java/com/javanibble/module_08/section_05/LedgerRecoveryTest.java) |

**Damage is limited to a block.** A reader can skip a corrupt block by moving to the next sync marker. The `repair` command in `avro-tools` does the same.

When a block fails, `LedgerRecovery` calls `sync(previousSync() + 1)`, which moves it past the damaged block's start to the next intact sync marker. The tests damage a Snappy-compressed ledger by flipping bytes.

| Damage | What is lost | Why |
| --- | --- | --- |
| Bytes inside a block's compressed data | That block | The block fails to decompress before any of its records is returned |
| A sync marker | The block before it and the block after it | The block before fails its sync check, and the search for the next marker passes over the intact block after it |

**What the tests show**

- An undamaged file recovers all 1,000 entries.
- A plain reader stops at the first damaged block, with an `AvroRuntimeException` that wraps an `IOException`.
- Damaged data costs exactly its own block. Two damaged blocks are skipped separately.
- A damaged sync marker costs two blocks.
- `avro-tools repair -o all` reports one corrupt block and saves the same entries as `LedgerRecovery`.

Avro has no checksum of its own. Without compression, or with a codec that doesn't notice damage, a block may fail part-way through after returning some records, or not fail at all and return wrong values. In that case the `repair` command can also save the readable records before the damage.
