package com.learningplatform.accounts.domain;

import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** A signed-in session (FR-002, FR-007, SRS 7.3). It ends when it expires or is revoked. */
public final class Session {

    private final String token;
    private final UserId user;
    private final Instant issuedAt;
    private final Instant expiresAt;
    private Instant revokedAt;

    public Session(String token, UserId user, Instant issuedAt, Instant expiresAt) {
        this.token = Objects.requireNonNull(token, "Session token must not be null");
        this.user = Objects.requireNonNull(user, "Session user must not be null");
        this.issuedAt = Objects.requireNonNull(issuedAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        if (!expiresAt.isAfter(issuedAt)) {
            throw new IllegalArgumentException("A session must expire after it is issued");
        }
    }

    /** Rebuilds a session read back from storage, signed out or not (SRS 7.3, FR-007). */
    public static Session restore(String token, UserId user, Instant issuedAt, Instant expiresAt, Optional<Instant> revokedAt) {
        Session session = new Session(token, user, issuedAt, expiresAt);
        session.revokedAt = revokedAt.orElse(null);
        return session;
    }

    public boolean isActiveAt(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = Objects.requireNonNull(now);
        }
    }

    public String token() {
        return token;
    }

    public UserId user() {
        return user;
    }

    public Instant issuedAt() {
        return issuedAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Optional<Instant> revokedAt() {
        return Optional.ofNullable(revokedAt);
    }
}
