package com.learningplatform.accounts.api;

import java.time.Duration;

/** Sign-in with this contact is paused after too many wrong passwords (SRS 7.3, A-47). The HTTP layer answers 429. */
public final class TooManySignInAttemptsException extends RuntimeException {

    private final transient Duration remaining;

    public TooManySignInAttemptsException(Duration wait) {
        super("Too many wrong passwords. Please try again in " + minutes(wait) + ".");
        this.remaining = wait;
    }

    /** How long until the next attempt is accepted. */
    public Duration remaining() {
        return remaining;
    }

    private static String minutes(Duration wait) {
        long minutes = Math.max(1, wait.plusSeconds(59).toMinutes());
        return minutes == 1 ? "1 minute" : minutes + " minutes";
    }
}
