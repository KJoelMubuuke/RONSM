package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A-52: premium lessons are opened with a lesson pass, bought for a day, a week or a month. */
class LessonPassPurchaseTest {

    private static final Money WEEKLY_PRICE = Money.of(8000, "UGX");

    private final CommerceFixture fixture = new CommerceFixture();
    private final ResourceRef lesson =
            fixture.catalog.add(ResourceType.LESSON, PublicationStatus.PUBLISHED, AccessLevel.PREMIUM, Money.of(3000, "UGX"));

    @Test
    void thePassesAndTheirStandardPrices() {
        assertEquals(List.of(
                        new LessonPassOffer(LessonPassPlan.DAILY, Duration.ofDays(1), Money.of(1500, "UGX")),
                        new LessonPassOffer(LessonPassPlan.WEEKLY, Duration.ofDays(7), WEEKLY_PRICE),
                        new LessonPassOffer(LessonPassPlan.MONTHLY, Duration.ofDays(30), Money.of(25000, "UGX"))),
                fixture.passPricing.offers());
    }

    @Test
    void aPaidPassOpensEveryPremiumLessonForItsDays() {
        PurchaseId purchase = fixture.buyPass(fixture.student, LessonPassPlan.WEEKLY, WEEKLY_PRICE);

        PurchaseView view = fixture.purchases.purchase(fixture.student, purchase);
        assertEquals(PaymentStatus.COMPLETED, view.status());
        assertEquals(new PurchaseItem.LessonPassItem(LessonPassPlan.WEEKLY), view.item());
        assertEquals(WEEKLY_PRICE, view.price());
        assertTrue(fixture.entitlements.canOpen(fixture.student.userId(), lesson));
        assertEquals(Optional.of(fixture.clock.instant().plus(Duration.ofDays(7))),
                fixture.purchases.lessonPassEnds(fixture.student));
    }

    @Test
    void aStartedPassOpensNothingUntilItIsPaid() { // SRS 7.2
        fixture.startPass(fixture.student, LessonPassPlan.DAILY);

        assertFalse(fixture.entitlements.canOpen(fixture.student.userId(), lesson));
    }

    @Test
    void aPassPaidWithTooLittleOpensNothing() { // A-22
        PurchaseId purchase = fixture.buyPass(fixture.student, LessonPassPlan.WEEKLY, Money.of(1500, "UGX"));

        assertEquals(PaymentStatus.FAILED, fixture.purchases.purchase(fixture.student, purchase).status());
        assertFalse(fixture.entitlements.canOpen(fixture.student.userId(), lesson));
    }

    @Test
    void aPaidPassIsConfirmedLikeAnyPurchase() { // FR-067
        PurchaseId purchase = fixture.buyPass(fixture.student, LessonPassPlan.DAILY, Money.of(1500, "UGX"));

        assertTrue(fixture.events.stream().anyMatch(event -> event instanceof PurchaseCompleted completed
                && completed.purchase().equals(purchase)
                && completed.item().equals(new PurchaseItem.LessonPassItem(LessonPassPlan.DAILY))));
    }

    @Test
    void aStudentMayBuyAnotherPassWhileOneRuns() {
        fixture.buyPass(fixture.student, LessonPassPlan.DAILY, Money.of(1500, "UGX"));

        fixture.buyPass(fixture.student, LessonPassPlan.WEEKLY, WEEKLY_PRICE);

        assertEquals(2, fixture.purchases.history(fixture.student).size());
    }

    @Test
    void aSecondPassIsNotStartedWhileThePaymentForTheFirstIsStillPending() { // A-25: never charged twice
        PurchaseId first = fixture.startPass(fixture.student, LessonPassPlan.WEEKLY);
        String reference = fixture.nextTransactionReference();
        fixture.gateway.pending(reference, WEEKLY_PRICE);
        fixture.purchases.submitPayment(fixture.student, first, reference);

        assertThrows(ConflictException.class, () -> fixture.startPass(fixture.student, LessonPassPlan.WEEKLY));
    }

    @Test
    void onlyStudentsBuyPasses() {
        assertThrows(AccessDeniedException.class, () -> fixture.startPass(fixture.admin, LessonPassPlan.DAILY));
    }

    /** Even a lesson priced before passes existed. */
    @Test
    void aPremiumLessonIsNotSoldOnItsOwn() {
        assertThrows(IllegalStateException.class, () -> fixture.start(fixture.student, lesson));
    }

    @Test
    void anAdministratorChangesAPassPriceAndOnlyLaterPurchasesPayIt() {
        PurchaseId before = fixture.startPass(fixture.student, LessonPassPlan.WEEKLY);

        fixture.passPricing.change(fixture.admin, LessonPassPlan.WEEKLY, Money.of(7000, "UGX"));

        assertEquals(WEEKLY_PRICE, fixture.purchases.purchase(fixture.student, before).price());
        PurchaseId after = fixture.startPass(fixture.otherStudent, LessonPassPlan.WEEKLY);
        assertEquals(Money.of(7000, "UGX"), fixture.purchases.purchase(fixture.otherStudent, after).price());
        assertEquals(Money.of(7000, "UGX"), fixture.passPricing.offers().get(1).price());
        assertTrue(fixture.audit.stream().anyMatch(entry -> entry.action().equals("SET_LESSON_PASS_PRICE UGX 7000")
                && entry.target().equals("lesson-pass:WEEKLY")));
    }

    @Test
    void onlyAdministratorsChangePassPricesAndAPriceIsAboveZero() {
        assertThrows(AccessDeniedException.class,
                () -> fixture.passPricing.change(fixture.student, LessonPassPlan.DAILY, Money.of(1000, "UGX")));
        assertThrows(IllegalArgumentException.class,
                () -> fixture.passPricing.change(fixture.admin, LessonPassPlan.DAILY, Money.of(0, "UGX")));
    }

    @Test
    void aRefundEndsThePass() { // FR-072, A-20
        PurchaseId purchase = fixture.buyPass(fixture.student, LessonPassPlan.WEEKLY, WEEKLY_PRICE);

        fixture.transactions.refund(fixture.admin, purchase);

        assertFalse(fixture.entitlements.canOpen(fixture.student.userId(), lesson));
    }

    @Test
    void passesAreCountedInTheSalesReport() { // A-27
        fixture.buyPass(fixture.student, LessonPassPlan.WEEKLY, WEEKLY_PRICE);
        fixture.buyPass(fixture.otherStudent, LessonPassPlan.WEEKLY, WEEKLY_PRICE);

        SalesReport report = fixture.transactions.salesReport(fixture.admin,
                fixture.clock.instant().minus(Duration.ofDays(1)), fixture.clock.instant().plus(Duration.ofDays(1)));

        assertEquals(List.of(new SalesLine(new PurchaseItem.LessonPassItem(LessonPassPlan.WEEKLY), 2,
                Money.of(16000, "UGX"))), report.lines());
    }
}
