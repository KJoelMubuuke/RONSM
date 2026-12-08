package com.learningplatform.content.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/** A student opened or downloaded a resource. Learning turns this into history (FR-059, FR-060). */
public record ResourceAccessed(UserId user, ResourceRef resource, Instant occurredAt) implements DomainEvent {
}
