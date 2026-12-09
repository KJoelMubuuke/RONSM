package com.learningplatform.accounts.domain;

import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** A single-use, expiring code that lets a user choose a new password (FR-003, assumption A-10). */
public final class PasswordResetToken {

    private final String code;
    private final UserId user;
    private final Instant expiresAt;
    private Instant usedAt;

    public PasswordResetToken(String code, UserId user, Instant expiresAt) {
        this.code = Objects.requireNonNull(code, "Reset code must not be null");
        this.user = Objects.requireNonNull(user, "Reset code must belong to a user");
        this.expiresAt = Objects.requireNonNull(expiresAt);
    }

    /** Rebuilds a reset code read back from storage, used or not (assumption A-10: single use). */
    public static PasswordResetToken restore(String code, UserId user, Instant expiresAt, Optional<Instant> usedAt) {
        PasswordResetToken token = new PasswordResetToken(code, user, expiresAt);
        token.usedAt = usedAt.orElse(null);
        return token;
    }

    public boolean isUsableAt(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    public void markUsed(Instant now) {
        if (!isUsableAt(now)) {
            throw new IllegalStateException("Reset code is expired or already used");
        }
        usedAt = now;
    }

    public String code() {
        return code;
    }

    public UserId user() {
        return user;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Optional<Instant> usedAt() {
        return Optional.ofNullable(usedAt);
    }
}
