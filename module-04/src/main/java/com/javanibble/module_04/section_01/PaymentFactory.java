package com.javanibble.module_04.section_01;

import java.time.LocalDate;

import com.javanibble.payments.initiation.Creditor;
import com.javanibble.payments.initiation.Currency;
import com.javanibble.payments.initiation.PaymentInitiation;
import com.javanibble.payments.initiation.Priority;

/**
 * Module 4.1 – generating classes with Maven.
 * <p>
 * The schema is the source of truth. The {@code avro-maven-plugin}'s
 * {@code schema} goal reads {@code src/main/avro/payment-initiation.avsc} during
 * {@code generate-sources} and writes Java classes to
 * {@code target/generated-sources/avro}: {@link PaymentInitiation},
 * {@link Creditor}, and the enums {@link Currency} and {@link Priority}. The
 * package comes from the schema's namespace. Never edit those classes; change
 * the schema and rebuild.
 * <p>
 * Each record class has typed getters and setters, a {@code Builder}, and its
 * schema in the static field {@code SCHEMA$}. Avro enums become Java enums.
 * The builder fills in schema defaults, like {@code GenericRecordBuilder} in
 * Module 3.2, and its {@code build()} fails if a field without a default was
 * never set.
 * <p>
 * This factory is the one place that knows how a payment is assembled.
 */
public final class PaymentFactory {

    private PaymentFactory() {
    }

    /** Creates a normal-priority payment with no remittance information. */
    public static PaymentInitiation newPayment(String instructionId, String debtorIban,
                                               String creditorName, String creditorIban,
                                               long amountInCents, Currency currency,
                                               LocalDate requestedExecutionDate) {
        return PaymentInitiation.newBuilder()
            .setInstructionId(instructionId)
            .setDebtorIban(debtorIban)
            .setCreditor(Creditor.newBuilder()
                .setName(creditorName)
                .setIban(creditorIban)
                .build())
            .setAmountInCents(amountInCents)
            .setCurrency(currency)
            .setRequestedExecutionDate(requestedExecutionDate.toString())
            .build();
    }

    /**
     * Returns an urgent copy of a payment with remittance information added.
     * The original is not changed: {@code newBuilder(payment)} starts from a copy.
     */
    public static PaymentInitiation urgent(PaymentInitiation payment, String remittanceInformation) {
        return PaymentInitiation.newBuilder(payment)
            .setPriority(Priority.URGENT)
            .setRemittanceInformation(remittanceInformation)
            .build();
    }
}
