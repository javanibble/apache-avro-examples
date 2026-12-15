package com.javanibble.module_03.section_01;

import java.util.List;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;

/**
 * Module 3.1 – SchemaBuilder.
 * <p>
 * Schemas can be built in code. {@link SchemaBuilder} is a fluent API that
 * produces the same {@link Schema} object as parsing an {@code .avsc} file:
 * {@link #cardPayment()} builds exactly the schema in {@code card-payment.avsc}.
 * <p>
 * The builder suits schemas that are only known at runtime. In
 * {@link #cardPayment(List)} the accepted currencies come from configuration
 * rather than from a file. It also catches some mistakes at compile time: a
 * default for an {@code int} field is set with {@code intDefault(int)}, so it
 * cannot be a string.
 * <p>
 * The chain mirrors the JSON. Each field starts with {@code name(...)}, then
 * {@code type()}, then a default or {@code noDefault()}. Shortcuts such as
 * {@code requiredString} and {@code optionalString} cover the common cases.
 */
public final class PaymentSchemaBuilder {

    /** The currencies in {@code card-payment.avsc}. */
    public static final List<String> DEFAULT_CURRENCIES = List.of("EUR", "GBP", "USD");

    private PaymentSchemaBuilder() {
    }

    /** Builds the same schema as {@code card-payment.avsc}, including its documentation. */
    public static Schema cardPayment() {
        return cardPayment(DEFAULT_CURRENCIES);
    }

    /**
     * Builds the card payment schema with a currency list supplied at runtime.
     * The builder checks each symbol's name, but happily builds an enum with no
     * symbols at all, which could never hold a value. Input from outside needs
     * that check here.
     *
     * @throws IllegalArgumentException if no currencies are given
     * @throws org.apache.avro.SchemaParseException if a currency is not a valid enum symbol
     */
    public static Schema cardPayment(List<String> currencies) {
        if (currencies.isEmpty()) {
            throw new IllegalArgumentException("At least one currency is required");
        }
        return SchemaBuilder.record("CardPayment")
            .namespace("com.javanibble.payments")
            .doc("A card payment authorised at a merchant.")
            .fields()
                .requiredString("paymentId")
                .name("cardToken")
                    .doc("A token that stands in for the card number, which is never stored.")
                    .type().stringType().noDefault()
                .requiredLong("amountInCents")
                .name("currency")
                    .type().enumeration("Currency").symbols(currencies.toArray(String[]::new))
                    .noDefault()
                .name("merchant")
                    .type(merchant())
                    .noDefault()
                .name("channel")
                    .type().enumeration("Channel").symbols("CHIP", "CONTACTLESS", "ONLINE")
                    .enumDefault("CHIP")
                .name("installments").type().intType().intDefault(1)
                .name("threeDSecure").type().booleanType().booleanDefault(false)
                .optionalString("reference")
            .endRecord();
    }

    private static Schema merchant() {
        return SchemaBuilder.record("Merchant")
            .namespace("com.javanibble.payments")
            .fields()
                .requiredString("merchantId")
                .requiredString("name")
                .name("categoryCode")
                    .doc("ISO 18245 merchant category code, such as 5411 for supermarkets.")
                    .type().intType().noDefault()
            .endRecord();
    }
}
