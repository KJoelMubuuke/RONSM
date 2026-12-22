package com.learningplatform.accounts.application;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Lifetimes the SRS leaves open (assumptions A-09, A-10). Configurable so they can be tuned without code changes.
 *
 * @param resetPage the web app's page where a reset code is used; a reset message links to it with the code (A-49)
 */
public record SecuritySettings(Duration sessionLifetime, Duration resetCodeLifetime, Optional<String> resetPage) {

    public SecuritySettings {
        Objects.requireNonNull(sessionLifetime);
        Objects.requireNonNull(resetCodeLifetime);
        Objects.requireNonNull(resetPage);
        if (sessionLifetime.isNegative() || sessionLifetime.isZero() || resetCodeLifetime.isNegative() || resetCodeLifetime.isZero()) {
            throw new IllegalArgumentException("Lifetimes must be positive");
        }
    }

    public static SecuritySettings defaults() {
        return new SecuritySettings(Duration.ofDays(30), Duration.ofHours(1), Optional.empty());
    }

    public SecuritySettings withResetPage(String address) {
        return new SecuritySettings(sessionLifetime, resetCodeLifetime, Optional.of(address));
    }
}
