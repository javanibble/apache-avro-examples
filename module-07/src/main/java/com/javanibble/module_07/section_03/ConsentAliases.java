package com.javanibble.module_07.section_03;

import com.javanibble.module_07.support.AvroBinary;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 7.3 – renaming with aliases.
 * <p>
 * Version 4 renames {@code customerId} to {@code psuId}, the open banking term
 * for the payment services user, and records the old name:
 * <pre>{"name": "psuId", "type": "string", "aliases": ["customerId"]}</pre>
 * Before resolving, the reader renames the writer's schema with
 * {@link Schema#applyAliases(Schema, Schema)}, so {@code customerId} in old data
 * is read as {@code psuId}. Records and other named types can have aliases too,
 * as {@code account-access-consent.avsc} shows.
 * <p>
 * An alias lives in the <em>reader's</em> schema. An old reader knows nothing
 * about the new name, so it can't find {@code customerId} in new data, and
 * fails unless {@code customerId} has a default. A rename is therefore only
 * backward compatible: upgrade readers first.
 */
public final class ConsentAliases {

    public static final Schema V1 = Schemas.load("/schemas/consent-v1.avsc");
    public static final Schema V4 = Schemas.load("/schemas/consent-v4.avsc");
    public static final Schema V4_NO_ALIAS = Schemas.load("/schemas/consent-v4-no-alias.avsc");
    public static final Schema ACCOUNT_ACCESS_CONSENT = Schemas.load("/schemas/account-access-consent.avsc");

    /** Writes a consent with its own schema and reads it back with another version's. */
    public GenericRecord readAs(GenericRecord written, Schema readerSchema) {
        return AvroBinary.readAs(written, readerSchema);
    }

    /** The writer's schema as the reader sees it, after the reader's aliases rename it. */
    public static Schema writerAsSeenBy(Schema writerSchema, Schema readerSchema) {
        return Schema.applyAliases(writerSchema, readerSchema);
    }
}
