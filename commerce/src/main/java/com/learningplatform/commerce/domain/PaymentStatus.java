package com.learningplatform.commerce.domain;

/**
 * SRS 12.3. The SRS leaves the exact transitions to the payment provider; this table is assumption A-21:
 * <pre>
 *   INITIATED --(transaction recorded)--> PENDING --(verified)--> COMPLETED --(refund)--> REFUNDED
 *       |                                   |  \
 *       +--(student gives up)--> CANCELLED <+   +--(declined)--> FAILED
 * </pre>
 * FAILED, CANCELLED and REFUNDED are final. A retry is a new purchase.
 */
public enum PaymentStatus {
    INITIATED,
    PENDING,
    COMPLETED,
    FAILED,
    CANCELLED,
    REFUNDED;

    public boolean canMoveTo(PaymentStatus next) {
        return switch (this) {
            case INITIATED -> next == PENDING || next == CANCELLED;
            case PENDING -> next == COMPLETED || next == FAILED || next == CANCELLED;
            case COMPLETED -> next == REFUNDED;
            case FAILED, CANCELLED, REFUNDED -> false;
        };
    }

    /** Money may still move: the outcome is not known yet. */
    public boolean isOpen() {
        return this == INITIATED || this == PENDING;
    }
}
