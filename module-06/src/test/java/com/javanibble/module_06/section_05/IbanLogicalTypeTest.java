package com.javanibble.module_06.section_05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.javanibble.module_06.support.AvroBinary;
import com.javanibble.module_06.support.Schemas;
import com.javanibble.transactions.Iban;

import org.apache.avro.Schema;
import org.apache.avro.SchemaParser;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.util.Utf8;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Module 6.5 – you can add domain types.
 * <p>
 * Registration is global: once any code in the JVM registers {@code iban}, it
 * stays registered. The generated class in Section 6.6 registers it too, so
 * these tests register it up front and use an unregistered name, {@code bic},
 * to show what an unknown logical type does.
 */
class IbanLogicalTypeTest {

    private static Schema transfer;

    @BeforeAll
    static void registerTheLogicalType() {
        IbanLogicalType.register();
        transfer = Schemas.load("/schemas/iban-transfer.avsc");
    }

    private GenericRecord transfer(Object debtorIban, Object creditorIban) {
        GenericRecord record = new GenericData.Record(transfer);
        record.put("debtorIban", debtorIban);
        record.put("creditorIban", creditorIban);
        record.put("amountInCents", 125_00L);
        return record;
    }

    @Test
    void parserRecognisesTheRegisteredType() {
        assertSame(IbanLogicalType.get(), transfer.getField("debtorIban").schema().getLogicalType());
    }

    @Test
    void unregisteredLogicalTypeIsIgnored() {
        assertNull(SchemaParser.parseSingle("""
            {"type": "string", "logicalType": "bic"}
            """).getLogicalType());
    }

    @Test
    void ibanOnANonStringTypeIsIgnored() {
        // validate() rejects an int, and the parser then ignores the logical type.
        assertNull(SchemaParser.parseSingle("""
            {"type": "int", "logicalType": "iban"}
            """).getLogicalType());
    }

    @Test
    void conversionGivesValidatedIbanObjects() {
        GenericRecord record = transfer(Iban.parse("NL91 ABNA 0417 1643 00"), Iban.parse("DE89370400440532013000"));

        GenericRecord decoded = IbanLogicalType.decode(transfer, IbanLogicalType.encode(transfer, record));

        Iban debtor = assertInstanceOf(Iban.class, decoded.get("debtorIban"));
        assertEquals("NL91ABNA0417164300", debtor.value());
        assertEquals("NL", debtor.countryCode());
    }

    @Test
    void bytesAreAnOrdinaryString() {
        byte[] bytes = IbanLogicalType.encode(transfer,
            transfer(Iban.parse("NL91ABNA0417164300"), Iban.parse("DE89370400440532013000")));

        GenericRecord withoutConversion = AvroBinary.decode(transfer, GenericData.get(), bytes);

        assertEquals(new Utf8("NL91ABNA0417164300"), withoutConversion.get("debtorIban"));
    }

    @Test
    void invalidIbanInTheBytesFailsWhenRead() {
        // Written by a producer that does not use the conversion, so nothing checked it.
        byte[] bytes = AvroBinary.encode(transfer, GenericData.get(), transfer("NL00ABNA0417164300", "DE89370400440532013000"));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> IbanLogicalType.decode(transfer, bytes));

        assertEquals("IBAN check digits do not match: NL00ABNA0417164300", e.getMessage());
    }

    @Test
    void ibanIsValidatedWhenCreated() {
        assertThrows(IllegalArgumentException.class, () -> Iban.parse("NL91ABNA0417164301"));
        assertThrows(IllegalArgumentException.class, () -> Iban.parse("not an iban"));
    }

    @Test
    void conversionRecommendsAStringSchema() {
        Schema recommended = new IbanConversion().getRecommendedSchema();

        assertEquals(Schema.Type.STRING, recommended.getType());
        assertEquals("iban", recommended.getLogicalType().getName());
    }
}
