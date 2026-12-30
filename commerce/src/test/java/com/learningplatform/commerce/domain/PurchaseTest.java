package com.learningplatform.commerce.domain;

import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofMinutes(5));
    private static final UserId BUYER = UserId.generate();
    private static final ResourceRef GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
    private static final Money PRICE = Money.of(5000, "UGX");

    private static Purchase newPurchase() {
        return new Purchase(PurchaseId.generate(), BUYER, GUIDE, PRICE, PaymentMethod.MOBILE_MONEY, NOW);
    }

    private static Purchase pendingPurchase() {
        Purchase purchase = newPurchase();
        purchase.recordTransaction("MM-1", NOW);
        return purchase;
    }

    @Test
    void aNewPurchaseIsInitiatedAndRecordsWhatWasBoughtAndWhen() { // FR-050, SRS 10.3
        Purchase purchase = newPurchase();

        assertEquals(PaymentStatus.INITIATED, purchase.status());
        assertEquals(BUYER, purchase.buyer());
        assertEquals(PurchaseItem.of(GUIDE), purchase.item());
        assertEquals(PRICE, purchase.price());
        assertEquals(NOW, purchase.initiatedAt());
        assertEquals(Optional.empty(), purchase.transactionReference());
        assertEquals(Optional.empty(), purchase.completedAt());
    }

    @Test
    void thePriceMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new Purchase(PurchaseId.generate(), BUYER, GUIDE,
                Money.of(0, "UGX"), PaymentMethod.MOBILE_MONEY, NOW));
    }

    @Test
    void recordingTheTransactionReferenceMakesThePaymentPending() { // FR-050
        Purchase purchase = newPurchase();

        purchase.recordTransaction("MM-1", LATER);

        assertEquals(PaymentStatus.PENDING, purchase.status());
        assertEquals(Optional.of("MM-1"), purchase.transactionReference());
        assertEquals(LATER, purchase.updatedAt());
    }

    @Test
    void theTransactionReferenceMustNotBeBlank() {
        assertThrows(IllegalArgumentException.class, () -> newPurchase().recordTransaction("  ", NOW));
    }

    @Test
    void aTransactionReferenceIsRecordedOnlyOnce() {
        Purchase purchase = pendingPurchase();

        assertThrows(IllegalStateException.class, () -> purchase.recordTransaction("MM-2", LATER));
        assertEquals(Optional.of("MM-1"), purchase.transactionReference());
    }

    @Test
    void completingRecordsTheCompletionTime() {
        Purchase purchase = pendingPurchase();

        purchase.complete(LATER);

        assertEquals(PaymentStatus.COMPLETED, purchase.status());
        assertEquals(Optional.of(LATER), purchase.completedAt());
    }

    @Test
    void aPurchaseCannotCompleteWithoutAPaymentBeingRecorded() { // SRS 7.2
        Purchase purchase = newPurchase();

        assertThrows(IllegalStateException.class, () -> purchase.complete(LATER));
        assertEquals(PaymentStatus.INITIATED, purchase.status());
    }

    @Test
    void aStudentCanCancelBeforePaying() {
        Purchase purchase = newPurchase();

        purchase.cancel(LATER);

        assertEquals(PaymentStatus.CANCELLED, purchase.status());
    }

    @Test
    void failedPurchasesAreFinal() { // FR-069: a retry is a new purchase
        Purchase purchase = pendingPurchase();
        purchase.fail(LATER);

        assertThrows(IllegalStateException.class, () -> purchase.complete(LATER));
        assertThrows(IllegalStateException.class, () -> purchase.cancel(LATER));
        assertEquals(PaymentStatus.FAILED, purchase.status());
    }

    @Test
    void onlyACompletedPurchaseCanBeRefunded() { // FR-072
        assertThrows(IllegalStateException.class, () -> pendingPurchase().refund(LATER));

        Purchase purchase = pendingPurchase();
        purchase.complete(NOW);
        purchase.refund(LATER);

        assertEquals(PaymentStatus.REFUNDED, purchase.status());
        assertThrows(IllegalStateException.class, () -> purchase.refund(LATER));
    }

    @Test
    void theErrorNamesBothStatuses() { // easier debugging
        Purchase purchase = newPurchase();

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> purchase.refund(LATER));

        assertTrue(error.getMessage().contains("INITIATED") && error.getMessage().contains("REFUNDED"),
                error.getMessage());
    }

    /** SRS 7.3, 12.3: a purchase read back from storage keeps its payment state, and the rules still apply. */
    @Test
    void aStoredPurchaseIsRestoredWithItsPaymentState() {
        PurchaseId id = PurchaseId.generate();

        Purchase purchase = Purchase.restore(id, BUYER, PurchaseItem.of(GUIDE), PRICE, PaymentMethod.MOBILE_MONEY, NOW,
                PaymentStatus.COMPLETED, Optional.of("MM-1"), LATER, Optional.of(LATER));

        assertEquals(id, purchase.id());
        assertEquals(BUYER, purchase.buyer());
        assertEquals(PurchaseItem.of(GUIDE), purchase.item());
        assertEquals(PRICE, purchase.price());
        assertEquals(PaymentMethod.MOBILE_MONEY, purchase.method());
        assertEquals(NOW, purchase.initiatedAt());
        assertEquals(PaymentStatus.COMPLETED, purchase.status());
        assertEquals(Optional.of("MM-1"), purchase.transactionReference());
        assertEquals(LATER, purchase.updatedAt());
        assertEquals(Optional.of(LATER), purchase.completedAt());
        assertFalse(purchase.isOpen());
        assertThrows(IllegalStateException.class, () -> purchase.complete(LATER)); // FR-070: never twice
        purchase.refund(LATER);
        assertEquals(PaymentStatus.REFUNDED, purchase.status());
    }

    /** Assumption A-21: a stored purchase can never come back in a state the payment flow cannot reach. */
    @Test
    void impossibleStoredPaymentStatesAreRefused() {
        // Past INITIATED there is a transaction reference; a cancel may come before or after it.
        assertThrows(IllegalArgumentException.class, () -> restore(PaymentStatus.PENDING, Optional.empty(), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> restore(PaymentStatus.INITIATED, Optional.of("MM-1"), Optional.empty()));
        assertEquals(PaymentStatus.CANCELLED, restore(PaymentStatus.CANCELLED, Optional.empty(), Optional.empty()).status());
        assertEquals(PaymentStatus.CANCELLED, restore(PaymentStatus.CANCELLED, Optional.of("MM-1"), Optional.empty()).status());
        // A completion time exactly when the payment completed (and stays after a refund).
        assertThrows(IllegalArgumentException.class, () -> restore(PaymentStatus.COMPLETED, Optional.of("MM-1"), Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> restore(PaymentStatus.FAILED, Optional.of("MM-1"), Optional.of(LATER)));
        assertEquals(PaymentStatus.REFUNDED, restore(PaymentStatus.REFUNDED, Optional.of("MM-1"), Optional.of(LATER)).status());
    }

    private static Purchase restore(PaymentStatus status, Optional<String> reference, Optional<Instant> completedAt) {
        return Purchase.restore(PurchaseId.generate(), BUYER, PurchaseItem.of(GUIDE), PRICE, PaymentMethod.MOBILE_MONEY, NOW,
                status, reference, LATER, completedAt);
    }
}
