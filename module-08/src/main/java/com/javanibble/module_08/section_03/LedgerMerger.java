package com.javanibble.module_08.section_03;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

import org.apache.avro.file.CodecFactory;
import org.apache.avro.file.DataFileStream;
import org.apache.avro.file.DataFileWriter;
import org.apache.avro.generic.GenericDatumReader;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 8.3 – appending and merging.
 * <p>
 * Files can grow without rewriting:
 * <ul>
 *   <li>{@link DataFileWriter#appendTo(File)} opens an existing file, takes its
 *       schema, codec and sync marker from the header, and adds new blocks at
 *       the end. The bytes already in the file stay as they are. A codec set on
 *       the writer beforehand is ignored.</li>
 *   <li>{@link DataFileWriter#appendAllFrom(DataFileStream, boolean)} copies
 *       every block of another file. When both files use the same codec and
 *       {@code recompress} is {@code false}, it copies the compressed blocks as
 *       they are, without decoding a single record. With different codecs it
 *       decompresses and recompresses each block.</li>
 * </ul>
 * {@code appendAllFrom} requires equal schemas, as {@link org.apache.avro.Schema#equals}
 * defines them: documentation may differ, but fields may not.
 */
public final class LedgerMerger {

    /** Adds entries to the end of an existing ledger file. */
    public void append(File ledger, List<GenericRecord> entries) {
        append(ledger, entries, null);
    }

    /**
     * Adds entries to the end of an existing ledger file, after asking for a codec.
     * The request has no effect: {@code appendTo} always uses the file's codec.
     */
    public void append(File ledger, List<GenericRecord> entries, CodecFactory requestedCodec) {
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>())) {
            if (requestedCodec != null) {
                writer.setCodec(requestedCodec);
            }
            writer.appendTo(ledger);
            for (GenericRecord entry : entries) {
                writer.append(entry);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Merges ledger files into a new file, in the order given, block by block.
     * The output uses the first file's schema and the given codec.
     */
    public void merge(List<File> inputs, File output, CodecFactory codec) throws IOException {
        try (DataFileWriter<GenericRecord> writer = new DataFileWriter<>(new GenericDatumWriter<>())) {
            writer.setCodec(codec);
            boolean created = false;
            for (File input : inputs) {
                try (InputStream in = new FileInputStream(input);
                     DataFileStream<GenericRecord> stream = new DataFileStream<>(in, new GenericDatumReader<>())) {
                    if (!created) {
                        writer.create(stream.getSchema(), output);
                        created = true;
                    }
                    writer.appendAllFrom(stream, false);
                }
            }
        }
    }
}
