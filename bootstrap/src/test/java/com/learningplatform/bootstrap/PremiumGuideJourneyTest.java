package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.commerce.domain.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.NewPremiumGuide;
import com.learningplatform.content.application.NewQuestionPaper;
import com.learningplatform.content.domain.guide.PremiumGuideId;
import com.learningplatform.content.domain.paper.QuestionPaperId;
import com.learningplatform.notifications.application.NotificationView;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.application.NewSupportRequest;
import com.learningplatform.support.domain.SupportCategory;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.Optional;

import static com.learningplatform.bootstrap.TestPlatform.pdf;
import static com.learningplatform.bootstrap.TestPlatform.refs;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 6.4 (free paper, paid guide), 12.1 (successful purchase), 12.2 (failed purchase), 6.9 and FR-071, end to end. */
class PremiumGuideJourneyTest {

    private static final Money PRICE = Money.of(5000, "UGX");

    private final TestPlatform fx = new TestPlatform();
    private final Platform platform = fx.platform;
    private final ResourceRef paper;
    private final ResourceRef guide;

    PremiumGuideJourneyTest() {
        QuestionPaperId paperId = platform.authoring().uploadQuestionPaper(fx.admin, new NewQuestionPaper(
                fx.details("UNEB Mathematics 2023 Paper 1", "S6", "Mathematics"), ExaminationType.PAST_PAPER,
                Year.of(2023), pdf("papers/uneb-maths-2023-p1.pdf")));
        paper = paperId.toRef();
        platform.publication().submitForReview(fx.admin, paper);
        fx.approveAndPublish(paper);

        PremiumGuideId guideId = platform.authoring().createPremiumGuide(fx.creator, new NewPremiumGuide(
                fx.details("Worked solutions: UNEB Mathematics 2023 Paper 1", "S6", "Mathematics"), paperId,
                pdf("guides/uneb-maths-2023-p1.pdf"), pdf("guides/uneb-maths-2023-p1-preview.pdf")));
        guide = guideId.toRef();
        platform.publication().submitForReview(fx.creator, guide);
        platform.publication().setPrice(fx.admin, guide, PRICE); // FR-049
        fx.approveAndPublish(guide);
    }

    private PurchaseView pay(Actor student, String transaction) {
        fx.clock.advance(Duration.ofMinutes(1));
        PurchaseId purchase = platform.purchases().initiatePurchase(student, guide, PaymentMethod.MOBILE_MONEY);
        return platform.purchases().submitPayment(student, purchase, transaction);
    }

    @Test
    void theFreePaperNeverDependsOnBuyingTheGuide() { // SRS 6.4
        List<ResourceSummary> found = platform.catalog().search(ContentQuery.everything()
                .ofType(ResourceType.QUESTION_PAPER).inSubject(fx.curriculum.subject("Mathematics")).inYear(Year.of(2023)));

        assertEquals(List.of(paper), refs(found));
        assertTrue(platform.contentAccess().download(fx.student, paper).downloadAllowed());
    }

    @Test
    void aStudentBuysTheGuideForAPaper() { // SRS 12.1
        // Steps 2-3: the guide is offered with its description, price and a free preview.
        ResourceSummary offered = platform.catalog().guidesFor(new QuestionPaperId(paper.id())).getFirst();
        assertEquals(guide, offered.ref());
        assertEquals(Optional.of(PRICE), offered.price());
        assertTrue(offered.previewAvailable());
        assertTrue(platform.contentAccess().preview(guide).isPresent());
        assertThrows(AccessDeniedException.class, () -> platform.contentAccess().open(fx.student, guide));

        // Steps 4-8: purchase, provider processes, backend verifies, access granted.
        fx.platform.paymentGateway().succeeded("MTN-0001", PRICE);
        assertEquals(PaymentStatus.COMPLETED, pay(fx.student, "MTN-0001").status());

        // Step 9 and FR-067: the guide opens, sits in the library and the purchase is confirmed.
        assertEquals(guide, platform.contentAccess().open(fx.student, guide).resource());
        assertEquals(List.of(guide), refs(platform.dashboard().dashboard(fx.student).purchased()));
        NotificationView confirmation = platform.notifications().inbox(fx.student).getFirst();
        assertEquals(NotificationCategory.PURCHASE_CONFIRMATION, confirmation.category());
        assertTrue(confirmation.body().contains("UGX 5000"), confirmation.body());
    }

    @Test
    void aFailedPaymentGrantsNothingAndTheStudentCanRetry() { // SRS 12.2
        fx.platform.paymentGateway().failed("MTN-0002");
        assertEquals(PaymentStatus.FAILED, pay(fx.student, "MTN-0002").status());
        assertThrows(AccessDeniedException.class, () -> platform.contentAccess().open(fx.student, guide));

        fx.platform.paymentGateway().succeeded("MTN-0003", PRICE);
        assertEquals(PaymentStatus.COMPLETED, pay(fx.student, "MTN-0003").status());
        assertEquals(guide, platform.contentAccess().open(fx.student, guide).resource());

        List<PaymentStatus> transactions = platform.transactions().allTransactions(fx.admin).stream()
                .map(PurchaseView::status).toList();
        assertEquals(List.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED), transactions); // FR-068
    }

    @Test
    void aStuckPaymentIsReportedAndCorrectedByAnAdministrator() { // FR-069, FR-071, FR-072
        fx.platform.paymentGateway().pending("MTN-0004", PRICE);
        PurchaseView pending = pay(fx.student, "MTN-0004");
        assertEquals(PaymentStatus.PENDING, pending.status());

        SupportRequestId report = platform.support().submit(fx.student, new NewSupportRequest(
                SupportCategory.PAYMENT_PROBLEM, "I paid with MTN-0004 but the guide is locked", guide));
        assertEquals(List.of(report), platform.support().openRequests(fx.admin).stream()
                .map(request -> request.id()).toList());

        fx.platform.paymentGateway().succeeded("MTN-0004", PRICE); // the provider settles late
        assertEquals(PaymentStatus.COMPLETED, platform.purchases().refreshStatus(fx.admin, pending.id()).status());
        platform.support().resolve(fx.admin, report, "Payment confirmed by the provider; access granted");

        assertEquals(guide, platform.contentAccess().open(fx.student, guide).resource());
        assertEquals(List.of(), platform.support().openRequests(fx.admin));
    }

    @Test
    void withdrawingAGuideKeepsItForBuyersAndTellsThem() { // SRS 6.9, FR-047, A-18
        fx.platform.paymentGateway().succeeded("MTN-0005", PRICE);
        pay(fx.student, "MTN-0005");
        Actor otherStudent = fx.newUser("+256700000002", Role.STUDENT);
        fx.clock.advance(Duration.ofDays(1));

        platform.publication().archive(fx.admin, guide);

        assertEquals(NotificationCategory.PURCHASED_RESOURCE_CHANGE,
                platform.notifications().inbox(fx.student).getFirst().category());
        assertEquals(guide, platform.contentAccess().open(fx.student, guide).resource());
        assertThrows(NotFoundException.class, () -> platform.contentAccess().open(otherStudent, guide));
        assertEquals(List.of(), platform.catalog().guidesFor(new QuestionPaperId(paper.id())));
    }
}
