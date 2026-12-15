package com.javanibble.module_05.section_04;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;

import com.javanibble.audit.AuditAction;
import com.javanibble.audit.AuditEvent;
import com.javanibble.audit.AuditEventRecord;

import org.apache.avro.Schema.Field;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 5.4 – three models, one format.
 * <p>
 * One audit event, held as a {@link GenericRecord}, an {@link AuditEventRecord}
 * (specific) and an {@link AuditEvent} (reflect).
 */
class AuditEventModelsTest {

    private final AuditEventModels models = new AuditEventModels();

    private final AuditEvent event = new AuditEvent(
        "E-1", 1_767_225_600_000L, "u-1001", AuditAction.LOGIN, true, List.of("mobile", "mfa"));

    private final byte[] genericBytes = models.writeGeneric(models.toGeneric(event));
    private final byte[] specificBytes = models.writeSpecific(models.toSpecific(event));
    private final byte[] reflectBytes = models.writeReflect(event);

    @Test
    void allThreeModelsWriteIdenticalBytes() {
        assertArrayEquals(genericBytes, specificBytes);
        assertArrayEquals(genericBytes, reflectBytes);
        assertEquals(32, genericBytes.length);
    }

    @Test
    void schemasMatchFieldForFieldThoughNotByName() {
        assertEquals(
            models.reflectSchema().getFields().stream().map(Field::name).toList(),
            models.fileSchema().getFields().stream().map(Field::name).toList());
        assertNotEquals(models.reflectSchema().getFullName(), models.fileSchema().getFullName());
    }

    @Test
    void specificReaderReadsReflectBytes() {
        AuditEventRecord record = models.readSpecific(reflectBytes);

        assertEquals("E-1", record.getEventId());
        assertEquals(AuditAction.LOGIN, record.getAction());
        assertEquals(List.of("mobile", "mfa"), record.getTags());
    }

    @Test
    void reflectReaderReadsGenericBytes() {
        assertEquals(event, models.readReflect(genericBytes));
    }

    @Test
    void genericReaderReadsSpecificBytes() {
        GenericRecord record = models.readGeneric(specificBytes);

        assertEquals("u-1001", record.get("actorId"));
        assertInstanceOf(GenericData.EnumSymbol.class, record.get("action"));
    }

    @Test
    void eachModelGivesItsOwnJavaTypes() {
        GenericRecord generic = models.readGeneric(genericBytes);
        AuditEventRecord specific = models.readSpecific(genericBytes);
        AuditEvent reflect = models.readReflect(genericBytes);

        // The same enum value, three ways.
        assertInstanceOf(GenericData.EnumSymbol.class, generic.get("action"));
        assertEquals(AuditAction.LOGIN, specific.getAction());
        assertEquals(AuditAction.LOGIN, reflect.getAction());
    }

    @Test
    void specificRecordIsAlsoAGenericRecord() {
        GenericRecord asGeneric = models.toSpecific(event);

        assertEquals("E-1", asGeneric.get("eventId"));
        assertEquals(AuditEventRecord.SCHEMA$, asGeneric.getSchema());
    }
}
