package com.learningplatform.commerce.domain;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * One attempt by a student to buy one resource (SRS 10.3) or one lesson pass (A-52). It records what was bought, at what price,
 * how it was paid, the provider's transaction reference and the payment status (FR-050, FR-068).
 * <p>
 * A purchase never grants access by itself; the application layer asks Entitlements to do that once the
 * purchase is COMPLETED (SRS 7.2, 10.3 "record purchases separately").
 */
public final class Purchase {

    private final PurchaseId id;
    private final UserId buyer;
    private final PurchaseItem item;
    private final Money price;
    private final PaymentMethod method;
    private final Instant initiatedAt;

    private PaymentStatus status = PaymentStatus.INITIATED;
    private String transactionReference;
    private Instant updatedAt;
    private Instant completedAt;

    /** The price is copied from the catalogue now, so a later price change does not alter this purchase. */
    public Purchase(PurchaseId id, UserId buyer, PurchaseItem item, Money price, PaymentMethod method, Instant now) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.buyer = Objects.requireNonNull(buyer, "buyer must not be null");
        this.item = Objects.requireNonNull(item, "item must not be null");
        this.price = Objects.requireNonNull(price, "price must not be null");
        this.method = Objects.requireNonNull(method, "payment method must not be null");
        this.initiatedAt = Objects.requireNonNull(now, "time must not be null");
        this.updatedAt = now;
        if (!price.isPositive()) {
            throw new IllegalArgumentException("A purchase price must be positive, was " + price);
        }
    }

    /** One premium resource, the student's to keep. */
    public Purchase(PurchaseId id, UserId buyer, ResourceRef resource, Money price, PaymentMethod method, Instant now) {
        this(id, buyer, PurchaseItem.of(resource), price, method, now);
    }

    /**
     * Rebuilds a purchase read back from storage (SRS 7.3). Refuses a state the payment flow of
     * assumption A-21 cannot reach: past INITIATED there is a transaction reference (a cancel may come
     * before it), and there is a completion time exactly when the payment completed, refunded or not.
     */
    public static Purchase restore(PurchaseId id, UserId buyer, PurchaseItem item, Money price, PaymentMethod method,
                                   Instant initiatedAt, PaymentStatus status, Optional<String> transactionReference,
                                   Instant updatedAt, Optional<Instant> completedAt) {
        Objects.requireNonNull(status, "status must not be null");
        boolean needsReference = status != PaymentStatus.INITIATED && status != PaymentStatus.CANCELLED;
        if (needsReference && transactionReference.isEmpty()
                || status == PaymentStatus.INITIATED && transactionReference.isPresent()) {
            throw new IllegalArgumentException("A %s purchase %s a transaction reference".formatted(
                    status, needsReference ? "needs" : "cannot have"));
        }
        boolean completed = status == PaymentStatus.COMPLETED || status == PaymentStatus.REFUNDED;
        if (completed != completedAt.isPresent()) {
            throw new IllegalArgumentException("A purchase has a completion time exactly when its payment completed");
        }
        Purchase purchase = new Purchase(id, buyer, item, price, method, initiatedAt);
        purchase.status = status;
        purchase.transactionReference = transactionReference.orElse(null);
        purchase.updatedAt = Objects.requireNonNull(updatedAt, "time must not be null");
        purchase.completedAt = completedAt.orElse(null);
        return purchase;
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

    public PurchaseItem item() {
        return item;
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
        return "Purchase %s of %s [%s]".formatted(id.value(), item, status);
    }
}
