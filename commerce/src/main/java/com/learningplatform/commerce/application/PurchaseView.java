package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.domain.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Optional;

/** A purchase as the student's receipt and history, or the administrator's transaction list, show it (FR-050, FR-067, FR-068). */
public record PurchaseView(PurchaseId id, UserId buyer, ResourceRef resource, Money price, PaymentMethod method,
                           PaymentStatus status, Optional<String> transactionReference, Instant initiatedAt,
                           Instant updatedAt, Optional<Instant> completedAt) {

    static PurchaseView of(Purchase purchase) {
        return new PurchaseView(purchase.id(), purchase.buyer(), purchase.resource(), purchase.price(), purchase.method(),
                purchase.status(), purchase.transactionReference(), purchase.initiatedAt(), purchase.updatedAt(),
                purchase.completedAt());
    }
}
