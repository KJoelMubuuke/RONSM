package com.learningplatform.content.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Instant;

/** A new lesson, material, paper or guide is available (SRS 6.9: notify new content). */
public record ResourcePublished(ResourceRef resource, String title, Instant occurredAt) implements DomainEvent {
}
