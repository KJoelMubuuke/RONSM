package com.learningplatform.accounts.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/** An email address, kept in lower case so that the same address is always one account (assumption A-13). */
public record EmailAddress(String value) implements ContactIdentifier {

    // Deliberately simple: something@something.something, with no spaces. Real proof is the reset message arriving.
    private static final Pattern SHAPE = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public EmailAddress {
        if (value == null) {
            throw new IllegalArgumentException("Email address is required");
        }
        value = value.strip().toLowerCase(Locale.ROOT);
        if (!SHAPE.matcher(value).matches()) {
            throw new IllegalArgumentException("Not a valid email address: " + value);
        }
    }
}
