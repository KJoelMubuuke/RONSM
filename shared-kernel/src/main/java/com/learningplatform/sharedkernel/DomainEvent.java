package com.learningplatform.sharedkernel;

import java.time.Instant;

/**
 * Something that happened in one module that other modules may react to
 * (e.g. Content publishes ResourcePublished, Notifications reacts).
 * Events let a module announce facts without knowing who listens.
 */
public interface DomainEvent {
    Instant occurredAt();
}
