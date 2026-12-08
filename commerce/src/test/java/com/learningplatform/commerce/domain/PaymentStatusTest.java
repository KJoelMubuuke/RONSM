package com.learningplatform.commerce.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS 12.3 lists the statuses and says the exact transitions depend on the provider.
 * The transitions below are assumption A-21 (docs/assumptions.md).
 */
class PaymentStatusTest {

    private static final Set<String> ALLOWED = Set.of(
            "INITIATED>PENDING", "INITIATED>CANCELLED",
            "PENDING>COMPLETED", "PENDING>FAILED", "PENDING>CANCELLED",
            "COMPLETED>REFUNDED");

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "INITIATED, PENDING",     // the payment flow returned a transaction reference
            "INITIATED, CANCELLED",   // the student gave up before paying
            "PENDING,   COMPLETED",   // the provider confirmed the payment
            "PENDING,   FAILED",      // the provider declined it
            "PENDING,   CANCELLED",   // the provider reports it cancelled
            "COMPLETED, REFUNDED"     // FR-072
    })
    void theseTransitionsAreAllowed(PaymentStatus from, PaymentStatus to) {
        assertTrue(from.canMoveTo(to));
    }

    @Test
    void everyOtherTransitionIsRefused() {
        for (PaymentStatus from : PaymentStatus.values()) {
            for (PaymentStatus to : PaymentStatus.values()) {
                boolean expected = ALLOWED.contains(from + ">" + to);
                assertEquals(expected, from.canMoveTo(to), from + " -> " + to);
            }
        }
    }

    @Test
    void onlyInitiatedAndPendingPurchasesAreStillOpen() {
        assertTrue(PaymentStatus.INITIATED.isOpen());
        assertTrue(PaymentStatus.PENDING.isOpen());
        assertFalse(PaymentStatus.COMPLETED.isOpen());
        assertFalse(PaymentStatus.FAILED.isOpen());
        assertFalse(PaymentStatus.CANCELLED.isOpen());
        assertFalse(PaymentStatus.REFUNDED.isOpen());
    }
}
