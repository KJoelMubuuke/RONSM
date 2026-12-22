package com.learningplatform.accounts.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/**
 * Published when an account is erased for good (A-11, A-50), so every module deletes what it keeps for that user.
 * Purchase records are the exception: they stay, by buyer id only, as the payment record.
 */
public record AccountErased(UserId user, Instant occurredAt) implements DomainEvent {
}
