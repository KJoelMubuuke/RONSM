package com.learningplatform.entitlements.domain;

import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A-52: one paid lesson pass. Every premium lesson may be opened from when it starts until, not including, when it
 * ends. One purchase pays for one pass, and a refund ends it (FR-070, FR-072).
 */
public final class LessonPass {

    private final UserId user;
    private final String sourceReference;
    private final Instant startsAt;
    private final Instant endsAt;
    private Instant revokedAt;

    public LessonPass(UserId user, String sourceReference, Instant startsAt, Instant endsAt) {
        this.user = Objects.requireNonNull(user, "A lesson pass must have a student");
        this.sourceReference = Objects.requireNonNull(sourceReference, "A lesson pass must name what paid for it");
        if (sourceReference.isBlank()) {
            throw new IllegalArgumentException("A lesson pass's source reference must not be blank");
        }
        this.startsAt = Objects.requireNonNull(startsAt, "A lesson pass must have a start");
        this.endsAt = Objects.requireNonNull(endsAt, "A lesson pass must have an end");
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("A lesson pass must end after it starts");
        }
    }

    public static LessonPass restore(UserId user, String sourceReference, Instant startsAt, Instant endsAt,
                                     Optional<Instant> revokedAt) {
        LessonPass pass = new LessonPass(user, sourceReference, startsAt, endsAt);
        revokedAt.ifPresent(pass::revoke);
        return pass;
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = Objects.requireNonNull(now);
        }
    }

    public boolean isActive() {
        return revokedAt == null;
    }

    /** Whether premium lessons may be opened at this moment. */
    public boolean covers(Instant moment) {
        return isActive() && !moment.isBefore(startsAt) && moment.isBefore(endsAt);
    }

    public UserId user() {
        return user;
    }

    public String sourceReference() {
        return sourceReference;
    }

    public Instant startsAt() {
        return startsAt;
    }

    public Instant endsAt() {
        return endsAt;
    }

    public Optional<Instant> revokedAt() {
        return Optional.ofNullable(revokedAt);
    }
}
