package com.learningplatform.accounts.domain;

import java.util.Objects;

/** The stored, one-way-hashed form of a password. The domain never sees how it was hashed. */
public record PasswordHash(String value) {

    public PasswordHash {
        Objects.requireNonNull(value, "Password hash must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Password hash must not be blank");
        }
    }

    @Override
    public String toString() {
        return "PasswordHash[hidden]"; // keep hashes out of logs
    }
}
