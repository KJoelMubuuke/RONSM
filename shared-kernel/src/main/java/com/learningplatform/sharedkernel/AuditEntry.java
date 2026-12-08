package com.learningplatform.sharedkernel;

import java.time.Instant;
import java.util.Objects;

/** One important administrative action (SRS 7.3, 17.2: "Sensitive administrative operations are logged"). */
public record AuditEntry(UserId actor, String action, String target, Instant occurredAt) {

    public AuditEntry {
        Objects.requireNonNull(actor, "Audit entry must name the actor");
        Objects.requireNonNull(action, "Audit entry must name the action");
        Objects.requireNonNull(target, "Audit entry must name the target");
        Objects.requireNonNull(occurredAt, "Audit entry must have a time");
        if (action.isBlank()) {
            throw new IllegalArgumentException("Audit action must not be blank");
        }
    }
}
