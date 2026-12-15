package com.javanibble.module_06.section_05;

import org.apache.avro.LogicalType;
import org.apache.avro.LogicalTypes;
import org.apache.avro.Schema;

/**
 * Creates the {@code iban} logical type when the parser meets
 * {@code "logicalType": "iban"}. Registered with {@link LogicalTypes#register}
 * at runtime (Section 6.5), and named in the plugin's
 * {@code customLogicalTypeFactories} at build time (Section 6.6).
 */
public class IbanLogicalTypeFactory implements LogicalTypes.LogicalTypeFactory {

    @Override
    public LogicalType fromSchema(Schema schema) {
        return IbanLogicalType.get();
    }

    @Override
    public String getTypeName() {
        return IbanLogicalType.NAME;
    }
}
