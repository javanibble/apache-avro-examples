package com.javanibble.module_04.section_03;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Optional;

import com.javanibble.module_04.section_03.BeneficiaryMapper.Payee;
import com.javanibble.payments.beneficiary.Beneficiary;
import com.javanibble.payments.initiation.PaymentInitiation;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericDatumWriter;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.GenericRecordBuilder;
import org.apache.avro.io.BinaryEncoder;
import org.apache.avro.io.EncoderFactory;
import org.apache.avro.specific.SpecificDatumWriter;
import org.junit.jupiter.api.Test;

/**
 * Module 4.3 – plugin settings shape the Java API.
 * <p>
 * {@code Beneficiary} was generated with {@code stringType=String},
 * {@code createSetters=false} and Optional getters for nullable fields.
 * {@code PaymentInitiation} was generated with the defaults. Some tests use
 * reflection to compare the two generated APIs.
 */
class BeneficiaryMapperTest {

    private final Payee payee = new Payee("B-1", "Acme BV", "DE89370400440532013000",
        Optional.of("COBADEFFXXX"), Optional.empty(), false);

    @Test
    void stringTypeChangesCharSequenceToString() throws NoSuchMethodException {
        assertEquals(CharSequence.class, PaymentInitiation.class.getMethod("getInstructionId").getReturnType());
        assertEquals(String.class, Beneficiary.class.getMethod("getName").getReturnType());
    }

    @Test
    void nullableFieldsGetOptionalGetters() throws NoSuchMethodException {
        assertEquals(Optional.class, Beneficiary.class.getMethod("getBic").getReturnType());
        assertEquals(String.class, Beneficiary.class.getMethod("getIban").getReturnType(), "non-nullable fields are unchanged");
        assertEquals(CharSequence.class, PaymentInitiation.class.getMethod("getRemittanceInformation").getReturnType());
    }

    @Test
    void recordHasNoSettersButItsBuilderDoes() {
        assertTrue(hasMethod(PaymentInitiation.class, "setInstructionId"));
        assertFalse(hasMethod(Beneficiary.class, "setName"));
        assertTrue(hasMethod(Beneficiary.Builder.class, "setName"));
    }

    @Test
    void mappingRoundTripNeedsNoConversions() {
        Beneficiary beneficiary = BeneficiaryMapper.toAvro(payee);

        assertEquals(Optional.of("COBADEFFXXX"), beneficiary.getBic());
        assertEquals(Optional.empty(), beneficiary.getNickname());
        assertEquals(payee, BeneficiaryMapper.fromAvro(beneficiary));
    }

    @Test
    void changeIsAModifiedCopy() {
        Beneficiary original = BeneficiaryMapper.toAvro(payee);

        Beneficiary verified = BeneficiaryMapper.markVerified(original);

        assertTrue(verified.getVerified());
        assertFalse(original.getVerified());
    }

    @Test
    void decodedStringsAreStringsNotUtf8() throws IOException {
        Beneficiary decoded = Beneficiary.getDecoder().decode(BeneficiaryMapper.toAvro(payee).toByteBuffer());

        assertInstanceOf(String.class, decoded.getName());
        assertEquals("Acme BV", decoded.getName());
    }

    @Test
    void stringTypeIsRecordedInTheGeneratedSchema() {
        Schema name = Beneficiary.getClassSchema().getField("name").schema();

        // The plugin adds the property that Module 2.1 set by hand.
        assertEquals("String", name.getProp("avro.java.string"));
    }

    @Test
    void optionsDoNotChangeTheBinaryFormat() throws IOException {
        Beneficiary beneficiary = BeneficiaryMapper.toAvro(payee);

        // The same schema without any generator options, as a generic record.
        Schema plain = SchemaBuilder.record("Beneficiary").namespace("com.javanibble.payments.beneficiary").fields()
            .requiredString("beneficiaryId")
            .requiredString("name")
            .requiredString("iban")
            .optionalString("bic")
            .optionalString("nickname")
            .name("verified").type().booleanType().booleanDefault(false)
            .endRecord();
        GenericRecord generic = new GenericRecordBuilder(plain)
            .set("beneficiaryId", "B-1").set("name", "Acme BV").set("iban", "DE89370400440532013000")
            .set("bic", "COBADEFFXXX")
            .build();

        assertNotEquals(plain, Beneficiary.getClassSchema(), "the schemas differ only in the avro.java.string property");
        assertArrayEquals(encodeGeneric(plain, generic), encodeSpecific(beneficiary));
    }

    @Test
    void builderStillRequiresFieldsWithoutDefaults() {
        assertThrows(org.apache.avro.AvroMissingFieldException.class,
            () -> Beneficiary.newBuilder().setBeneficiaryId("B-2").setName("Acme BV").build());
    }

    private static boolean hasMethod(Class<?> type, String name) {
        return Arrays.stream(type.getMethods()).map(Method::getName).anyMatch(name::equals);
    }

    private static byte[] encodeSpecific(Beneficiary beneficiary) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new SpecificDatumWriter<>(Beneficiary.class).write(beneficiary, encoder);
        encoder.flush();
        return out.toByteArray();
    }

    private static byte[] encodeGeneric(Schema schema, GenericRecord record) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryEncoder encoder = EncoderFactory.get().binaryEncoder(out, null);
        new GenericDatumWriter<GenericRecord>(schema).write(record, encoder);
        encoder.flush();
        return out.toByteArray();
    }
}
