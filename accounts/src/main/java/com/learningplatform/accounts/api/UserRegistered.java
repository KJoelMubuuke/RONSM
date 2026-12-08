package com.learningplatform.accounts.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/** Published when an account is created, so other modules (e.g. Notifications) can set up per-user data. */
public record UserRegistered(UserId user, Instant occurredAt) implements DomainEvent {
}
