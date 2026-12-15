package com.javanibble.module_03.section_03;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

/**
 * Module 3.3 – validating data.
 * <p>
 * Avro checks types, not business rules. {@link GenericData#validate(Schema, Object)}
 * answers one question: does this value fit the schema? It returns
 * {@code false} instead of throwing, so you can check a record before writing
 * it and report the problem yourself.
 * <p>
 * A schema cannot say that an amount must be positive or that a merchant
 * category code has four digits. A payment of {@code -500} cents fits the
 * schema perfectly. Those rules live in your own code, here in
 * {@link #businessRuleViolations(GenericRecord)}.
 * <p>
 * {@code validate} is also stricter than the writer in one way: it wants the
 * exact Java type for each Avro type. An {@code Integer} in a {@code long} field
 * is written without complaint, but does not validate.
 */
public final class PaymentValidator {

    /** The largest amount a single card payment may have, in cents. */
    public static final long MAX_AMOUNT_IN_CENTS = 10_000_00L;

    private final Schema schema;

    public PaymentValidator(Schema schema) {
        this.schema = Objects.requireNonNull(schema, "schema");
    }

    /** Whether every value in the record has the type its schema requires. */
    public boolean matchesSchema(Object payment) {
        return GenericData.get().validate(schema, payment);
    }

    /** Rules the schema cannot express. Assumes the record already matches the schema. */
    public List<String> businessRuleViolations(GenericRecord payment) {
        List<String> violations = new ArrayList<>();

        long amount = (Long) payment.get("amountInCents");
        if (amount <= 0) {
            violations.add("amountInCents must be positive, but was " + amount);
        } else if (amount > MAX_AMOUNT_IN_CENTS) {
            violations.add("amountInCents must be at most " + MAX_AMOUNT_IN_CENTS + ", but was " + amount);
        }

        if (!payment.get("cardToken").toString().startsWith("tok_")) {
            violations.add("cardToken must be a token starting with tok_, never a card number");
        }

        int categoryCode = (Integer) ((GenericRecord) payment.get("merchant")).get("categoryCode");
        if (categoryCode < 1000 || categoryCode > 9999) {
            violations.add("merchant.categoryCode must have four digits, but was " + categoryCode);
        }

        int installments = (Integer) payment.get("installments");
        if (installments < 1 || installments > 12) {
            violations.add("installments must be between 1 and 12, but was " + installments);
        }

        return violations;
    }

    /**
     * Checks the schema first, then the business rules. Returns every problem
     * found, or an empty list if the payment can be accepted.
     */
    public List<String> validate(GenericRecord payment) {
        if (!matchesSchema(payment)) {
            return List.of("payment does not match schema " + schema.getFullName());
        }
        return businessRuleViolations(payment);
    }
}
