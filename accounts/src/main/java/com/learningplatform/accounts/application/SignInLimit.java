package com.learningplatform.accounts.application;

import java.time.Duration;
import java.util.Objects;

/** How many wrong passwords one contact may give within a window of time (assumption A-47). */
public record SignInLimit(int attempts, Duration window) {

    public SignInLimit {
        Objects.requireNonNull(window);
        if (attempts < 1 || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("A sign-in limit needs at least one attempt and a positive window");
        }
    }

    public static SignInLimit defaults() {
        return new SignInLimit(10, Duration.ofMinutes(15));
    }
}
