package com.javanibble.module_04.section_03;

import java.util.Optional;

import com.javanibble.payments.beneficiary.Beneficiary;

/**
 * Module 4.3 – generator options.
 * <p>
 * Plugin settings shape the Java API, never the binary format. {@code beneficiary.avsc}
 * is compiled by a second plugin execution, in the module POM, with these options:
 * <table>
 *   <caption>Generator options used for Beneficiary</caption>
 *   <tr><th>Option</th><th>Effect</th></tr>
 *   <tr><td>{@code stringType = String}</td>
 *       <td>Fields, getters and builder methods use {@code String} instead of
 *           {@code CharSequence}, and the reader returns {@code String} instead of {@code Utf8}.</td></tr>
 *   <tr><td>{@code createSetters = false}</td>
 *       <td>The record has no setters. Use {@code Beneficiary.newBuilder(existing)} to change a copy.</td></tr>
 *   <tr><td>{@code gettersReturnOptional = true} and {@code optionalGettersForNullableFieldsOnly = true}</td>
 *       <td>Getters of {@code ["null", ...]} fields return {@link Optional}; the others are unchanged.</td></tr>
 * </table>
 * Compare with {@code PaymentInitiation}, compiled with the defaults.
 * <p>
 * This mapper converts between the generated class and {@link Payee}, the
 * application's own type. With these options the mapping needs no
 * {@code toString()} calls and no {@code null} checks.
 */
public final class BeneficiaryMapper {

    /** The application's view of a saved payee, independent of Avro. */
    public record Payee(String id, String name, String iban, Optional<String> bic,
                        Optional<String> nickname, boolean verified) {
    }

    private BeneficiaryMapper() {
    }

    public static Beneficiary toAvro(Payee payee) {
        return Beneficiary.newBuilder()
            .setBeneficiaryId(payee.id())
            .setName(payee.name())
            .setIban(payee.iban())
            .setBic(payee.bic().orElse(null))
            .setNickname(payee.nickname().orElse(null))
            .setVerified(payee.verified())
            .build();
    }

    public static Payee fromAvro(Beneficiary beneficiary) {
        return new Payee(
            beneficiary.getBeneficiaryId(),
            beneficiary.getName(),
            beneficiary.getIban(),
            beneficiary.getBic(),
            beneficiary.getNickname(),
            beneficiary.getVerified());
    }

    /** Records have no setters, so a change is a modified copy made through the builder. */
    public static Beneficiary markVerified(Beneficiary beneficiary) {
        return Beneficiary.newBuilder(beneficiary).setVerified(true).build();
    }
}
