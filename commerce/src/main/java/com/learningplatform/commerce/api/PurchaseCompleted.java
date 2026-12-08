package com.learningplatform.commerce.api;

import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/** A verified payment completed a purchase. Notifications sends the purchase confirmation (FR-067). */
public record PurchaseCompleted(PurchaseId purchase, UserId buyer, ResourceRef resource, Money amount, Instant occurredAt)
        implements DomainEvent {
}
