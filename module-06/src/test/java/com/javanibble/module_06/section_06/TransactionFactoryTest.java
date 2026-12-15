package com.javanibble.module_06.section_06;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.javanibble.module_06.section_05.IbanLogicalType;
import com.javanibble.transactions.AccountTransaction;
import com.javanibble.transactions.Iban;

import org.apache.avro.AvroTypeException;
import org.junit.jupiter.api.Test;

/**
 * Module 6.6 – generated code can use rich Java types.
 */
class TransactionFactoryTest {

    private final AccountTransaction rent = TransactionFactory.book(
        UUID.fromString("123e4567-e89b-12d3-a456-426614174000"),
        Iban.parse("NL91 ABNA 0417 1643 00"),
        Iban.parse("DE89370400440532013000"),
        new BigDecimal("1250.00"), "EUR",
        LocalDate.of(2026, 12, 15),
        Instant.parse("2026-12-15T09:30:00.123Z"),
        "December rent");

    @Test
    void gettersReturnJavaTypesNotBaseTypes() throws NoSuchMethodException {
        assertEquals(UUID.class, AccountTransaction.class.getMethod("getTransactionId").getReturnType());
        assertEquals(Iban.class, AccountTransaction.class.getMethod("getAccountIban").getReturnType());
        assertEquals(BigDecimal.class, AccountTransaction.class.getMethod("getAmount").getReturnType());
        assertEquals(LocalDate.class, AccountTransaction.class.getMethod("getValueDate").getReturnType());
        assertEquals(Instant.class, AccountTransaction.class.getMethod("getBookedAt").getReturnType());
    }

    @Test
    void roundTripKeepsEveryValue() throws IOException {
        AccountTransaction decoded = AccountTransaction.fromByteBuffer(rent.toByteBuffer());

        assertEquals(rent, decoded);
        assertEquals(new BigDecimal("1250.00"), decoded.getAmount());
        assertEquals("NL", decoded.getAccountIban().countryCode());
    }

    @Test
    void generatedClassRegistersTheCustomLogicalType() {
        // The plugin's customLogicalTypeFactories setting makes the class register it when loaded.
        assertEquals(IbanLogicalType.get(),
            AccountTransaction.getClassSchema().getField("accountIban").schema().getLogicalType());
    }

    @Test
    void amountThatNeedsRoundingFailsWhenWriting() {
        AccountTransaction fee = AccountTransaction.newBuilder(rent).setAmount(new BigDecimal("0.125")).build();

        AvroTypeException e = assertThrows(AvroTypeException.class, fee::toByteBuffer);

        assertEquals("Cannot encode decimal with scale 3 as scale 2 without rounding", e.getMessage());
    }

    @Test
    void invalidIbanInTheBytesFailsWhenRead() throws IOException {
        ByteBuffer buffer = rent.toByteBuffer();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        // Change one check digit, as a corrupted or hostile message might.
        String tampered = new String(bytes, StandardCharsets.ISO_8859_1).replace("NL91ABNA", "NL92ABNA");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> AccountTransaction.fromByteBuffer(ByteBuffer.wrap(tampered.getBytes(StandardCharsets.ISO_8859_1))));

        assertTrue(e.getMessage().startsWith("IBAN check digits do not match"));
    }

    @Test
    void logicalTypesAreStillInTheSchema() {
        var schema = AccountTransaction.getClassSchema();

        assertEquals("uuid", schema.getField("transactionId").schema().getLogicalType().getName());
        assertEquals("decimal", schema.getField("amount").schema().getLogicalType().getName());
        assertEquals("date", schema.getField("valueDate").schema().getLogicalType().getName());
        assertEquals("timestamp-millis", schema.getField("bookedAt").schema().getLogicalType().getName());
    }
}
