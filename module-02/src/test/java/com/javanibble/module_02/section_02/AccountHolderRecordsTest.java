package com.javanibble.module_02.section_02;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.util.List;

import com.javanibble.module_02.support.AvroBinary;

import org.apache.avro.Schema;
import org.apache.avro.Schema.Field;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

/**
 * Module 2.2 – records are ordered fields.
 * <p>
 * An account holds a holder, which holds an address. The tests navigate the
 * nesting and show that the bytes are the fields, depth first, with nothing in between.
 */
class AccountHolderRecordsTest {

    private final AccountHolderRecords records = new AccountHolderRecords();

    private final GenericRecord account = records.create(
        "NL91ABNA0417164300", "Ann Smith", "Damrak 1", "Amsterdam", "1012 LG", "NL");

    @Test
    void nestedFieldTypesAreRecords() {
        assertEquals(Schema.Type.RECORD, records.holderSchema().getType());
        assertEquals("com.javanibble.accounts.AccountHolder", records.holderSchema().getFullName());
        assertEquals("com.javanibble.accounts.Address", records.addressSchema().getFullName());
    }

    @Test
    void fieldsKeepTheirDeclaredOrder() {
        assertEquals(
            List.of("street", "city", "postalCode", "countryCode"),
            records.addressSchema().getFields().stream().map(Field::name).toList());
    }

    @Test
    void nestedValuesAreReachedStepByStep() {
        assertEquals("Amsterdam", AccountHolderRecords.cityOf(account));
    }

    @Test
    void roundTripKeepsTheNesting() {
        GenericRecord decoded = records.decode(records.encode(account));

        assertEquals(account, decoded);
        assertInstanceOf(GenericRecord.class, decoded.get("holder"));
        assertEquals("Amsterdam", AccountHolderRecords.cityOf(decoded));
    }

    @Test
    void nestedRecordIsWrittenInlineWithNoMarkers() {
        GenericRecord holder = (GenericRecord) account.get("holder");
        byte[] accountNumber = AvroBinary.encode(Schema.create(Schema.Type.STRING), "NL91ABNA0417164300");
        byte[] holderBytes = AvroBinary.encode(records.holderSchema(), holder);

        ByteArrayOutputStream expected = new ByteArrayOutputStream();
        expected.writeBytes(accountNumber);
        expected.writeBytes(holderBytes);

        // The account is exactly its account number followed by its holder.
        assertArrayEquals(expected.toByteArray(), records.encode(account));
        assertEquals(19 + 40, records.encode(account).length);
    }

    @Test
    void missingNestedRecordFailsWhenWriting() {
        GenericRecord noHolder = new GenericData.Record(records.accountSchema());
        noHolder.put("accountNumber", "NL91ABNA0417164300");

        NullPointerException e = assertThrows(NullPointerException.class, () -> records.encode(noHolder));

        assertEquals("null value for (non-nullable) AccountHolder at Account.holder", e.getMessage());
    }

    @Test
    void errorMessageGivesThePathToTheBadValue() {
        GenericRecord holder = (GenericRecord) account.get("holder");
        holder.put("address", "Damrak 1, Amsterdam");

        ClassCastException e = assertThrows(ClassCastException.class, () -> records.encode(account));

        assertEquals(
            "value Damrak 1, Amsterdam (a java.lang.String) cannot be cast to expected type Address at Account.holder.address",
            e.getMessage());
    }
}
