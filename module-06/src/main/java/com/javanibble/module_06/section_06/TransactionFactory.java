package com.javanibble.module_06.section_06;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.javanibble.transactions.AccountTransaction;
import com.javanibble.transactions.Iban;

/**
 * Module 6.6 – logical types in generated classes.
 * <p>
 * Generated code can use rich Java types. {@code AccountTransaction} is
 * generated from {@code src/main/avro/account-transaction.avsc}, and every
 * logical type in it becomes a Java type in the generated getters and builder:
 * <table>
 *   <caption>Logical types in AccountTransaction</caption>
 *   <tr><th>Field</th><th>Logical type</th><th>Java type</th><th>Because of</th></tr>
 *   <tr><td>transactionId</td><td>uuid</td><td>{@link UUID}</td><td>built in</td></tr>
 *   <tr><td>accountIban, counterpartyIban</td><td>iban</td><td>{@link Iban}</td>
 *       <td>{@code customLogicalTypeFactories} and {@code customConversions}</td></tr>
 *   <tr><td>amount</td><td>decimal(12, 2)</td><td>{@link BigDecimal}</td><td>{@code enableDecimalLogicalType}</td></tr>
 *   <tr><td>valueDate</td><td>date</td><td>{@link LocalDate}</td><td>built in</td></tr>
 *   <tr><td>bookedAt</td><td>timestamp-millis</td><td>{@link Instant}</td><td>built in</td></tr>
 * </table>
 * Without {@code enableDecimalLogicalType}, {@code amount} would be a
 * {@code ByteBuffer}; without the IBAN settings, the IBANs would be plain strings.
 * <p>
 * The generated class registers every conversion it needs in its own data
 * model, so encoding and decoding need no extra setup.
 */
public final class TransactionFactory {

    private TransactionFactory() {
    }

    public static AccountTransaction book(UUID transactionId, Iban account, Iban counterparty,
                                          BigDecimal amount, String currency,
                                          LocalDate valueDate, Instant bookedAt, String description) {
        return AccountTransaction.newBuilder()
            .setTransactionId(transactionId)
            .setAccountIban(account)
            .setCounterpartyIban(counterparty)
            .setAmount(amount)
            .setCurrency(currency)
            .setValueDate(valueDate)
            .setBookedAt(bookedAt)
            .setDescription(description)
            .build();
    }
}
