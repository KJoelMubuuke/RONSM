package com.learningplatform.accounts.application;

import java.time.Duration;
import java.util.Objects;

/** Lifetimes the SRS leaves open (assumptions A-09, A-10). Configurable so they can be tuned without code changes. */
public record SecuritySettings(Duration sessionLifetime, Duration resetCodeLifetime) {

    public SecuritySettings {
        Objects.requireNonNull(sessionLifetime);
        Objects.requireNonNull(resetCodeLifetime);
        if (sessionLifetime.isNegative() || sessionLifetime.isZero() || resetCodeLifetime.isNegative() || resetCodeLifetime.isZero()) {
            throw new IllegalArgumentException("Lifetimes must be positive");
        }
    }

    public static SecuritySettings defaults() {
        return new SecuritySettings(Duration.ofDays(30), Duration.ofHours(1));
    }
}
