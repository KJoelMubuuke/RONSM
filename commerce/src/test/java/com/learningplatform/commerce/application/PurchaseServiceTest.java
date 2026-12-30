package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.learningplatform.commerce.application.CommerceFixture.PRICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseServiceTest {

    private final CommerceFixture fx = new CommerceFixture();
    private final PurchaseService purchases = fx.purchases;

    private long completedEvents() {
        return fx.events.stream().filter(PurchaseCompleted.class::isInstance).count();
    }

    @Nested
    class StartingAPurchase {

        @Test
        void aStudentStartsAPurchaseAtTheDisplayedPrice() { // FR-044, FR-064
            PurchaseId id = fx.start(fx.student, fx.guide);

            PurchaseView purchase = purchases.purchase(fx.student, id);
            assertEquals(PaymentStatus.INITIATED, purchase.status());
            assertEquals(PRICE, purchase.price());
            assertEquals(PurchaseItem.of(fx.guide), purchase.item());
            assertEquals(PaymentMethod.MOBILE_MONEY, purchase.method());
        }

        @Test
        void startingAPurchaseNeverGrantsAccessByItself() { // SRS 7.2
            fx.start(fx.student, fx.guide);

            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void onlyStudentsBuyResources() { // SRS 4.1
            assertThrows(AccessDeniedException.class,
                    () -> purchases.initiatePurchase(fx.creator, fx.guide, PaymentMethod.GOOGLE_PLAY));
        }

        @Test
        void unknownOrUnpublishedResourcesCannotBeBought() {
            ResourceRef unknown = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
            ResourceRef draft = fx.catalog.add(PublicationStatus.DRAFT, AccessLevel.PREMIUM, PRICE);
            ResourceRef archived = fx.catalog.add(PublicationStatus.ARCHIVED, AccessLevel.PREMIUM, PRICE);

            assertThrows(NotFoundException.class, () -> fx.start(fx.student, unknown));
            assertThrows(NotFoundException.class, () -> fx.start(fx.student, draft));
            assertThrows(NotFoundException.class, () -> fx.start(fx.student, archived));
        }

        @Test
        void freeResourcesAreNotSold() { // SRS 6.4: free papers stay free
            ResourceRef free = fx.catalog.add(PublicationStatus.PUBLISHED, AccessLevel.FREE, null);

            assertThrows(IllegalStateException.class, () -> fx.start(fx.student, free));
        }

        @Test
        void aResourceTheStudentAlreadyOwnsIsNotSoldAgain() { // prevents duplicate charges
            fx.buy(fx.student, fx.guide);

            assertThrows(ConflictException.class, () -> fx.start(fx.student, fx.guide));
        }

        @Test
        void aLaterPriceChangeDoesNotChangeAStartedPurchase() { // FR-049
            PurchaseId id = fx.start(fx.student, fx.guide);

            fx.catalog.changePrice(fx.guide, Money.of(8000, "UGX"));

            assertEquals(PRICE, purchases.purchase(fx.student, id).price());
        }
    }

    @Nested
    class Paying {

        @Test
        void aVerifiedPaymentCompletesThePurchaseAndGrantsAccess() { // SRS 12.1, FR-045, FR-046, FR-066
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.succeeded("MM-77", PRICE);

            PurchaseView result = purchases.submitPayment(fx.student, id, "MM-77");

            assertEquals(PaymentStatus.COMPLETED, result.status());
            assertEquals(Optional.of("MM-77"), result.transactionReference()); // FR-050
            assertEquals(Optional.of(fx.clock.instant()), result.completedAt());
            assertTrue(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void aCompletedPurchaseIsConfirmed() { // FR-067: Notifications sends the confirmation
            PurchaseId id = fx.buy(fx.student, fx.guide);

            assertEquals(List.of(new PurchaseCompleted(id, fx.student.userId(), PurchaseItem.of(fx.guide), PRICE, fx.clock.instant())),
                    fx.events);
        }

        @Test
        void aPendingPaymentGrantsNothingUntilTheProviderConfirmsIt() { // FR-069, SRS 7.2
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.pending("MM-5", PRICE);

            assertEquals(PaymentStatus.PENDING, purchases.submitPayment(fx.student, id, "MM-5").status());
            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));

            fx.gateway.succeeded("MM-5", PRICE);
            assertEquals(PaymentStatus.COMPLETED, purchases.refreshStatus(fx.student, id).status());
            assertTrue(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void aDeclinedPaymentIsRecordedAsFailedAndGrantsNothing() { // SRS 12.2 steps 11-12
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.failed("MM-6");

            assertEquals(PaymentStatus.FAILED, purchases.submitPayment(fx.student, id, "MM-6").status());
            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
            assertEquals(0, completedEvents());
        }

        @Test
        void aPaymentTheProviderCancelledIsRecordedAsCancelled() { // FR-069
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.cancelled("MM-7");

            assertEquals(PaymentStatus.CANCELLED, purchases.submitPayment(fx.student, id, "MM-7").status());
        }

        @Test
        void aTransactionTheProviderDoesNotKnowIsTreatedAsFailed() { // SRS 7.3, 17.2: confirmations cannot be forged
            PurchaseId id = fx.start(fx.student, fx.guide);

            assertEquals(PaymentStatus.FAILED, purchases.submitPayment(fx.student, id, "MADE-UP").status());
            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void aPaymentForTheWrongAmountIsNotAccepted() { // A-22
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.succeeded("MM-8", Money.of(500, "UGX"));

            assertEquals(PaymentStatus.FAILED, purchases.submitPayment(fx.student, id, "MM-8").status());
            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void oneTransactionCannotPayForTwoPurchases() { // FR-070
            fx.gateway.succeeded("MM-9", PRICE);
            purchases.submitPayment(fx.student, fx.start(fx.student, fx.guide), "MM-9");
            PurchaseId second = fx.start(fx.otherStudent, fx.guide);

            assertThrows(ConflictException.class, () -> purchases.submitPayment(fx.otherStudent, second, "MM-9"));
            assertFalse(fx.entitlements.hasAccess(fx.otherStudent.userId(), fx.guide));
        }

        @Test
        void checkingACompletedPurchaseAgainGrantsAndConfirmsNothingTwice() { // FR-070
            PurchaseId id = fx.buy(fx.student, fx.guide);

            purchases.refreshStatus(fx.student, id);
            purchases.refreshStatus(fx.student, id);

            assertEquals(1, completedEvents());
            assertEquals(List.of(fx.guide), fx.entitlements.resourcesOf(fx.student.userId()));
        }

        @Test
        void onlyTheBuyerSubmitsThePayment() {
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.succeeded("MM-10", PRICE);

            assertThrows(AccessDeniedException.class, () -> purchases.submitPayment(fx.otherStudent, id, "MM-10"));
        }

        @Test
        void anUnknownPurchaseIsNotFound() {
            assertThrows(NotFoundException.class,
                    () -> purchases.submitPayment(fx.student, PurchaseId.generate(), "MM-11"));
        }
    }

    @Nested
    class Retrying { // SRS 12.2 steps 13-14

        @Test
        void aStudentCanRetryAfterAFailedPayment() {
            PurchaseId first = fx.start(fx.student, fx.guide);
            fx.gateway.failed("MM-20");
            purchases.submitPayment(fx.student, first, "MM-20");

            PurchaseId retry = fx.buy(fx.student, fx.guide);

            assertEquals(PaymentStatus.COMPLETED, purchases.purchase(fx.student, retry).status());
            assertEquals(PaymentStatus.FAILED, purchases.purchase(fx.student, first).status());
        }

        @Test
        void retryingCancelsAnEarlierAttemptThatWasNeverPaid() {
            PurchaseId abandoned = fx.start(fx.student, fx.guide);

            fx.start(fx.student, fx.guide);

            assertEquals(PaymentStatus.CANCELLED, purchases.purchase(fx.student, abandoned).status());
        }

        @Test
        void retryingWhileAPaymentIsStillPendingIsRefusedAfterAskingTheProvider() {
            PurchaseId pending = fx.start(fx.student, fx.guide);
            fx.gateway.pending("MM-21", PRICE);
            purchases.submitPayment(fx.student, pending, "MM-21");
            int checksBefore = fx.gateway.checks("MM-21");

            assertThrows(ConflictException.class, () -> fx.start(fx.student, fx.guide));
            assertEquals(checksBefore + 1, fx.gateway.checks("MM-21"));
        }

        @Test
        void retryingAfterAPendingPaymentWentThroughGrantsAccessInsteadOfChargingAgain() {
            PurchaseId pending = fx.start(fx.student, fx.guide);
            fx.gateway.pending("MM-22", PRICE);
            purchases.submitPayment(fx.student, pending, "MM-22");
            fx.gateway.succeeded("MM-22", PRICE);

            assertThrows(ConflictException.class, () -> fx.start(fx.student, fx.guide));
            assertTrue(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
            assertEquals(PaymentStatus.COMPLETED, purchases.purchase(fx.student, pending).status());
        }

        @Test
        void aStudentCanCancelAPurchaseTheyHaveNotPaidFor() {
            PurchaseId id = fx.start(fx.student, fx.guide);

            purchases.cancel(fx.student, id);

            assertEquals(PaymentStatus.CANCELLED, purchases.purchase(fx.student, id).status());
        }

        @Test
        void nobodyElseCanCancelAStudentsPurchase() {
            PurchaseId id = fx.start(fx.student, fx.guide);

            assertThrows(AccessDeniedException.class, () -> purchases.cancel(fx.otherStudent, id));
            assertEquals(PaymentStatus.INITIATED, purchases.purchase(fx.student, id).status());
        }
    }

    @Nested
    class History { // FR-050, FR-068

        @Test
        void studentsSeeTheirOwnPurchasesNewestFirst() {
            ResourceRef secondGuide = fx.catalog.add(PublicationStatus.PUBLISHED, AccessLevel.PREMIUM, PRICE);
            PurchaseId first = fx.buy(fx.student, fx.guide);
            PurchaseId second = fx.buy(fx.student, secondGuide);
            fx.buy(fx.otherStudent, fx.guide);

            List<PurchaseId> history = purchases.history(fx.student).stream().map(PurchaseView::id).toList();

            assertEquals(List.of(second, first), history);
        }

        @Test
        void aPurchaseIsVisibleToItsBuyerAndToAdministratorsOnly() {
            PurchaseId id = fx.buy(fx.student, fx.guide);

            assertEquals(id, purchases.purchase(fx.admin, id).id());
            assertThrows(AccessDeniedException.class, () -> purchases.purchase(fx.otherStudent, id));
        }

        @Test
        void anAdministratorCanRecheckAStudentsPaymentWithTheProvider() { // FR-071, FR-072: corrections
            PurchaseId id = fx.start(fx.student, fx.guide);
            fx.gateway.pending("MM-30", PRICE);
            purchases.submitPayment(fx.student, id, "MM-30");
            fx.clock.advance(Duration.ofHours(2));
            fx.gateway.succeeded("MM-30", PRICE);

            assertEquals(PaymentStatus.COMPLETED, purchases.refreshStatus(fx.admin, id).status());
            assertTrue(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
            assertThrows(AccessDeniedException.class, () -> purchases.refreshStatus(fx.otherStudent, id));
        }
    }
}
