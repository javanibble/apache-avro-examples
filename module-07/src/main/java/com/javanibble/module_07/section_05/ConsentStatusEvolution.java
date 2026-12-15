package com.javanibble.module_07.section_05;

import com.javanibble.module_07.support.AvroBinary;
import com.javanibble.module_07.support.Schemas;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 7.5 – evolving enums and unions.
 * <p>
 * New values break old readers. Version 2 adds the {@code EXPIRED} status and
 * lets a {@code ThirdPartyProvider} record appear in the {@code changedBy} union.
 * <ul>
 *   <li><b>Enums.</b> Symbols are matched by name. An old reader that meets
 *       an unknown symbol fails, unless its enum has a {@code default} symbol to
 *       fall back to. Give every enum a default, such as {@code UNKNOWN}, in its
 *       <em>first</em> version: the default must be in the old reader's schema,
 *       so it can't be added later for readers already deployed.</li>
 *   <li><b>Unions.</b> A union has no such fallback. An old reader fails on a
 *       value from a branch it doesn't have.</li>
 * </ul>
 * In both cases the failure happens only for data that uses the new value.
 * Data that sticks to old values reads fine, so tests with typical data can
 * miss the problem. Section 7.6 finds it from the schemas alone.
 */
public final class ConsentStatusEvolution {

    public static final Schema V1 = Schemas.load("/schemas/consent-status-v1.avsc");
    public static final Schema V1_WITH_DEFAULT = Schemas.load("/schemas/consent-status-v1-with-default.avsc");
    public static final Schema V2 = Schemas.load("/schemas/consent-status-v2.avsc");

    /** Creates a status change for any version. */
    public GenericRecord statusChange(Schema version, String consentId, String status, Object changedBy) {
        GenericRecord change = new GenericData.Record(version);
        change.put("consentId", consentId);
        change.put("status", new GenericData.EnumSymbol(version.getField("status").schema(), status));
        change.put("changedBy", changedBy);
        return change;
    }

    /** Creates the version 2 record for a change made by a third party. */
    public GenericRecord thirdParty(String tppId, String name) {
        Schema provider = V2.getField("changedBy").schema().getTypes().get(2);
        GenericRecord thirdParty = new GenericData.Record(provider);
        thirdParty.put("tppId", tppId);
        thirdParty.put("name", name);
        return thirdParty;
    }

    /** Writes a status change with its own schema and reads it back with another version's. */
    public GenericRecord readAs(GenericRecord written, Schema readerSchema) {
        return AvroBinary.readAs(written, readerSchema);
    }

    /** The status as an old or new reader sees it. */
    public String statusAsReadBy(GenericRecord written, Schema readerSchema) {
        return readAs(written, readerSchema).get("status").toString();
    }
}
