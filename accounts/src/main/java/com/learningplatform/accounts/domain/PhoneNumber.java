package com.learningplatform.accounts.domain;

import java.util.regex.Pattern;

/**
 * A phone number in international E.164 form, e.g. +256772123456 (assumption A-08).
 * Spaces and dashes are removed; which countries are "supported" (FR-001) is left to configuration later.
 */
public record PhoneNumber(String value) implements ContactIdentifier {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");

    public PhoneNumber {
        if (value == null) {
            throw new IllegalArgumentException("Phone number is required");
        }
        value = value.replaceAll("[\\s-]", "");
        if (!E164.matcher(value).matches()) {
            throw new IllegalArgumentException("Phone numbers must start with + and the country code, e.g. +256772123456");
        }
    }
}
