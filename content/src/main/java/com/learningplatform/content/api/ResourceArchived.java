package com.learningplatform.content.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Instant;

/** A resource was withdrawn from the catalogue (SRS 6.9: "Changes to purchased-resource availability"). */
public record ResourceArchived(ResourceRef resource, String title, Instant occurredAt) implements DomainEvent {
}
