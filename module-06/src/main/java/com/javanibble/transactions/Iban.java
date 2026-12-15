package com.javanibble.transactions;

import java.math.BigInteger;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * An International Bank Account Number, checked when it is created.
 * <p>
 * An IBAN is a two-letter country code, two check digits and up to 30 letters
 * and digits. The check digits make the whole number divisible by 97 when it is
 * read in a particular way (ISO 13616), which catches almost every typing mistake.
 * <p>
 * Spaces are allowed when parsing, because IBANs are usually printed in groups
 * of four, and are removed. {@link #toString()} returns the compact form.
 *
 * @param value the IBAN in compact form, such as NL91ABNA0417164300
 */
public record Iban(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}");

    public Iban {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Not an IBAN: " + value);
        }
        if (!hasValidCheckDigits(value)) {
            throw new IllegalArgumentException("IBAN check digits do not match: " + value);
        }
    }

    /** Parses an IBAN, ignoring spaces and letter case. */
    public static Iban parse(CharSequence text) {
        return new Iban(text.toString().replace(" ", "").toUpperCase(Locale.ROOT));
    }

    public String countryCode() {
        return value.substring(0, 2);
    }

    @Override
    public String toString() {
        return value;
    }

    private static boolean hasValidCheckDigits(String iban) {
        // Move the first four characters to the end, then replace each letter with two digits (A = 10 ... Z = 35).
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.getNumericValue(c));
        }
        return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }
}
