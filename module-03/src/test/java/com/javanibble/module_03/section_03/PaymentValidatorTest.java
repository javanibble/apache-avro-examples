package com.javanibble.module_03.section_03;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.javanibble.module_03.support.AvroBinary;
import com.javanibble.module_03.support.Schemas;

import org.apache.avro.AvroTypeException;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.avro.generic.GenericRecordBuilder;
import org.junit.jupiter.api.Test;

/**
 * Module 3.3 – Avro checks types, not business rules.
 */
class PaymentValidatorTest {

    private final Schema schema = Schemas.load("/schemas/card-payment.avsc");
    private final PaymentValidator validator = new PaymentValidator(schema);

    private GenericRecord payment(long amountInCents, String cardToken, int categoryCode) {
        GenericRecord merchant = new GenericRecordBuilder(schema.getField("merchant").schema())
            .set("merchantId", "M-77")
            .set("name", "Corner Shop")
            .set("categoryCode", categoryCode)
            .build();
        return new GenericRecordBuilder(schema)
            .set("paymentId", "P-1")
            .set("cardToken", cardToken)
            .set("amountInCents", amountInCents)
            .set("currency", new GenericData.EnumSymbol(schema.getField("currency").schema(), "EUR"))
            .set("merchant", merchant)
            .build();
    }

    private final GenericRecord valid = payment(2_500L, "tok_4242", 5411);

    @Test
    void validPaymentPassesBothChecks() {
        assertTrue(validator.matchesSchema(valid));
        assertEquals(List.of(), validator.validate(valid));
    }

    @Test
    void negativeAmountFitsTheSchema() {
        GenericRecord refundInDisguise = payment(-500L, "tok_4242", 5411);

        assertTrue(validator.matchesSchema(refundInDisguise), "a long is a long, whatever its sign");
        assertEquals(List.of("amountInCents must be positive, but was -500"), validator.validate(refundInDisguise));
    }

    @Test
    void everyBusinessRuleViolationIsReported() {
        GenericRecord bad = payment(20_000_00L, "4111111111111111", 541);
        bad.put("installments", 36);

        assertEquals(List.of(
            "amountInCents must be at most 1000000, but was 2000000",
            "cardToken must be a token starting with tok_, never a card number",
            "merchant.categoryCode must have four digits, but was 541",
            "installments must be between 1 and 12, but was 36"), validator.validate(bad));
    }

    @Test
    void wrongJavaTypeDoesNotMatch() {
        valid.put("amountInCents", "2500");

        assertFalse(validator.matchesSchema(valid));
        assertEquals(List.of("payment does not match schema com.javanibble.payments.CardPayment"), validator.validate(valid));
    }

    @Test
    void missingRequiredValueDoesNotMatch() {
        valid.put("cardToken", null);

        assertFalse(validator.matchesSchema(valid));
    }

    @Test
    void plainStringIsNotAnEnumValue() {
        valid.put("currency", "EUR");

        assertFalse(validator.matchesSchema(valid));
    }

    @Test
    void unknownEnumSymbolDoesNotMatch() {
        valid.put("currency", new GenericData.EnumSymbol(schema.getField("currency").schema(), "JPY"));

        assertFalse(validator.matchesSchema(valid));
    }

    @Test
    void problemInANestedRecordIsFound() {
        ((GenericRecord) valid.get("merchant")).put("categoryCode", 5411L);

        assertFalse(validator.matchesSchema(valid));
    }

    @Test
    void validateReturnsFalseWhereTheWriterThrows() {
        valid.put("currency", "EUR");

        assertFalse(validator.matchesSchema(valid));
        assertThrows(AvroTypeException.class, () -> AvroBinary.encode(schema, valid));
    }

    @Test
    void validateIsStricterThanTheWriterAboutNumbers() {
        valid.put("amountInCents", 2_500); // an Integer, not a Long

        assertFalse(validator.matchesSchema(valid));
        // The writer converts the Integer to a long without complaint.
        assertEquals(2_500L, ((GenericRecord) AvroBinary.decode(schema, AvroBinary.encode(schema, valid))).get("amountInCents"));
    }
}
