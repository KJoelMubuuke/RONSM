package com.learningplatform.accounts.domain;

import java.util.Objects;

/** The rule a new password must meet (assumption A-07; the SRS does not define one). */
public final class PasswordPolicy {

    public static final int MINIMUM_LENGTH = 8;

    private PasswordPolicy() {
    }

    public static void requireAcceptable(String rawPassword) {
        Objects.requireNonNull(rawPassword, "Password must not be null");
        if (rawPassword.length() < MINIMUM_LENGTH) {
            throw new IllegalArgumentException("Password must have at least " + MINIMUM_LENGTH + " characters");
        }
    }
}
