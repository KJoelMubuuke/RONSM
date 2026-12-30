package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Currency;
import java.util.List;
import java.util.Map;

import static com.learningplatform.commerce.application.CommerceFixture.PRICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 4.3: administrators monitor transactions, handle refunds and view sales. */
class TransactionAdminServiceTest {

    private final CommerceFixture fx = new CommerceFixture();
    private final TransactionAdminService transactions = fx.transactions;

    @Test
    void administratorsSeeEveryTransactionNewestFirst() { // FR-068
        PurchaseId first = fx.buy(fx.student, fx.guide);
        PurchaseId second = fx.start(fx.otherStudent, fx.guide);

        assertEquals(List.of(second, first), transactions.allTransactions(fx.admin).stream().map(PurchaseView::id).toList());
    }

    @Test
    void onlyAdministratorsSeeAllTransactions() {
        assertThrows(AccessDeniedException.class, () -> transactions.allTransactions(fx.student));
    }

    @Test
    void aRefundRemovesAccessAndIsAudited() { // FR-072, A-20
        PurchaseId id = fx.buy(fx.student, fx.guide);

        transactions.refund(fx.admin, id);

        assertEquals(PaymentStatus.REFUNDED, fx.purchases.purchase(fx.admin, id).status());
        assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        assertEquals(List.of(new AuditEntry(fx.admin.userId(), "REFUND", id.asReference(), fx.clock.instant())), fx.audit);
    }

    @Test
    void onlyCompletedPurchasesCanBeRefunded() {
        PurchaseId unpaid = fx.start(fx.student, fx.guide);

        assertThrows(IllegalStateException.class, () -> transactions.refund(fx.admin, unpaid));
    }

    @Test
    void onlyAdministratorsRefund() {
        PurchaseId id = fx.buy(fx.student, fx.guide);

        assertThrows(AccessDeniedException.class, () -> transactions.refund(fx.student, id));
    }

    @Test
    void theSalesReportCountsCompletedPurchasesInThePeriod() { // SRS 4.3, 14.1
        ResourceRef cheapGuide = fx.catalog.add(PublicationStatus.PUBLISHED, AccessLevel.PREMIUM, Money.of(2000, "UGX"));
        fx.buy(fx.student, fx.guide);                                   // before the period
        Instant from = fx.clock.instant().plus(Duration.ofSeconds(1));
        fx.buy(fx.otherStudent, fx.guide);                              // counted
        fx.buy(fx.student, cheapGuide, Money.of(2000, "UGX"));           // counted
        PurchaseId refunded = fx.buy(fx.otherStudent, cheapGuide, Money.of(2000, "UGX"));
        transactions.refund(fx.admin, refunded);                        // refunded: not revenue
        fx.start(fx.thirdStudent, fx.guide);                      // never paid
        Instant to = fx.clock.instant().plus(Duration.ofSeconds(1));
        fx.clock.advance(Duration.ofDays(1));
        fx.buy(fx.thirdStudent, fx.guide);                        // after the period

        SalesReport report = transactions.salesReport(fx.admin, from, to);

        assertEquals(List.of(new SalesLine(PurchaseItem.of(fx.guide), 1, PRICE), new SalesLine(PurchaseItem.of(cheapGuide), 1, Money.of(2000, "UGX"))),
                report.lines());
        assertEquals(Map.of(Currency.getInstance("UGX"), Money.of(7000, "UGX")), report.totals());
    }

    @Test
    void onlyAdministratorsSeeSalesReports() {
        Instant now = fx.clock.instant();

        assertThrows(AccessDeniedException.class, () -> transactions.salesReport(fx.creator, now, now));
    }

    @Test
    void aReportPeriodMustNotEndBeforeItStarts() {
        Instant now = fx.clock.instant();

        assertThrows(IllegalArgumentException.class, () -> transactions.salesReport(fx.admin, now, now.minusSeconds(1)));
    }
}
