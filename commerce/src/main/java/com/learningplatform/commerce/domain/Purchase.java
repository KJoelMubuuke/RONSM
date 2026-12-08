package com.learningplatform.commerce.domain;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * One attempt by a student to buy one resource (SRS 10.3). It records what was bought, at what price,
 * how it was paid, the provider's transaction reference and the payment status (FR-050, FR-068).
 * <p>
 * A purchase never grants access by itself; the application layer asks Entitlements to do that once the
 * purchase is COMPLETED (SRS 7.2, 10.3 "record purchases separately").
 */
public final class Purchase {

    private final PurchaseId id;
    private final UserId buyer;
    private final ResourceRef resource;
    private final Money price;
    private final PaymentMethod method;
    private final Instant initiatedAt;

    private PaymentStatus status = PaymentStatus.INITIATED;
    private String transactionReference;
    private Instant updatedAt;
    private Instant completedAt;

    /** The price is copied from the catalogue now, so a later price change does not alter this purchase. */
    public Purchase(PurchaseId id, UserId buyer, ResourceRef resource, Money price, PaymentMethod method, Instant now) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.buyer = Objects.requireNonNull(buyer, "buyer must not be null");
        this.resource = Objects.requireNonNull(resource, "resource must not be null");
        this.price = Objects.requireNonNull(price, "price must not be null");
        this.method = Objects.requireNonNull(method, "payment method must not be null");
        this.initiatedAt = Objects.requireNonNull(now, "time must not be null");
        this.updatedAt = now;
        if (!price.isPositive()) {
            throw new IllegalArgumentException("A purchase price must be positive, was " + price);
        }
    }

    /** The payment flow has started at the provider and gave this reference (FR-050). */
    public void recordTransaction(String reference, Instant now) {
        Objects.requireNonNull(reference, "transaction reference must not be null");
        if (reference.isBlank()) {
            throw new IllegalArgumentException("A transaction reference must not be blank");
        }
        moveTo(PaymentStatus.PENDING, now);
        this.transactionReference = reference.strip();
    }

    /** The provider confirmed the payment. Only a pending payment, which has a reference, can complete. */
    public void complete(Instant now) {
        moveTo(PaymentStatus.COMPLETED, now);
        this.completedAt = now;
    }

    public void fail(Instant now) {
        moveTo(PaymentStatus.FAILED, now);
    }

    public void cancel(Instant now) {
        moveTo(PaymentStatus.CANCELLED, now);
    }

    /** FR-072. */
    public void refund(Instant now) {
        moveTo(PaymentStatus.REFUNDED, now);
    }

    public boolean isOpen() {
        return status.isOpen();
    }

    private void moveTo(PaymentStatus next, Instant now) {
        Objects.requireNonNull(now, "time must not be null");
        if (!status.canMoveTo(next)) {
            throw new IllegalStateException("Purchase %s cannot move from %s to %s".formatted(id.value(), status, next));
        }
        status = next;
        updatedAt = now;
    }

    public PurchaseId id() {
        return id;
    }

    public UserId buyer() {
        return buyer;
    }

    public ResourceRef resource() {
        return resource;
    }

    public Money price() {
        return price;
    }

    public PaymentMethod method() {
        return method;
    }

    public PaymentStatus status() {
        return status;
    }

    public Optional<String> transactionReference() {
        return Optional.ofNullable(transactionReference);
    }

    public Instant initiatedAt() {
        return initiatedAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Optional<Instant> completedAt() {
        return Optional.ofNullable(completedAt);
    }

    @Override
    public String toString() {
        return "Purchase %s of %s [%s]".formatted(id.value(), resource, status);
    }
}
