package com.learningplatform.accounts.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/** An account-security event (SRS 6.9): the user should be told their password changed. */
public record PasswordChanged(UserId user, Instant occurredAt) implements DomainEvent {
}
