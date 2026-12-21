package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.TooManySignInAttemptsException;
import com.learningplatform.accounts.application.port.FailedSignInRepository;
import com.learningplatform.accounts.domain.ContactIdentifier;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Stops password guessing (SRS 7.3, A-47): once a contact has used up its {@link SignInLimit}, sign-in waits until the
 * oldest of those failures is out of the window. Attempts made while waiting are not counted, so nobody can keep a
 * student locked out for longer. It counts contacts without an account too, so it never reveals which ones have one.
 */
public final class SignInLimiter {

    private final FailedSignInRepository failures;
    private final SignInLimit limit;
    private final Clock clock;

    public SignInLimiter(FailedSignInRepository failures, SignInLimit limit, Clock clock) {
        this.failures = Objects.requireNonNull(failures);
        this.limit = Objects.requireNonNull(limit);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Called before the password is looked at, so a blocked guess learns nothing and costs no hashing. */
    void requireAllowed(ContactIdentifier contact) {
        Instant now = clock.instant();
        List<Instant> recent = failures.after(contact, now.minus(limit.window()));
        if (recent.size() >= limit.attempts()) {
            Instant oldestThatCounts = recent.get(recent.size() - limit.attempts());
            throw new TooManySignInAttemptsException(Duration.between(now, oldestThatCounts.plus(limit.window())));
        }
    }

    void failed(ContactIdentifier contact) {
        Instant now = clock.instant();
        failures.forgetUntil(now.minus(limit.window()));
        failures.add(contact, now);
    }

    void succeeded(ContactIdentifier contact) {
        failures.forget(contact);
    }
}
