package com.learningplatform.bootstrap.storage;

import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.bootstrap.CurriculumSeed;
import com.learningplatform.bootstrap.Platform;
import com.learningplatform.bootstrap.SeededCurriculum;
import com.learningplatform.bootstrap.Storage;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.commerce.domain.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.NewPremiumGuide;
import com.learningplatform.content.application.NewQuestionPaper;
import com.learningplatform.content.domain.Classification;
import com.learningplatform.content.domain.ContentOrigin;
import com.learningplatform.content.domain.ContentSource;
import com.learningplatform.content.domain.DocumentFile;
import com.learningplatform.content.domain.DocumentFormat;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.content.domain.guide.PremiumGuideId;
import com.learningplatform.content.domain.paper.QuestionPaperId;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SRS 7.3 "Recover purchase entitlements after application restarts", for the whole platform: a second
 * platform started on the same PostgreSQL database sees everything the first one did.
 */
class PlatformRestartTest {

    private static final String PASSWORD = "password-123";
    private static final Money PRICE = Money.of(5000, "UGX");

    private final Clock clock = Clock.fixed(Instant.parse("2026-03-02T07:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    private Platform start() {
        return Platform.create(clock, new Pbkdf2PasswordHasher(1_000), Storage.postgres(TestDatabase.dataSource()));
    }

    @Test
    void aPurchasedGuideStillOpensAfterARestart() {
        // Before the restart: SRS 12.1, a student buys the guide for a free paper.
        Platform before = start();
        before.authentication().registerFirstAdministrator("admin@school.ug", PASSWORD);
        Actor admin = before.authentication().authenticate(before.authentication().signIn("admin@school.ug", PASSWORD).token());
        SeededCurriculum curriculum = CurriculumSeed.ugandaSecondary(before.curriculum(), admin);
        ResourceDetails details = new ResourceDetails("UNEB Mathematics 2023 Paper 1", "",
                Classification.of(curriculum.level("S6"), curriculum.subject("Mathematics")),
                new ContentSource(ContentOrigin.OFFICIAL_EXAMINATION, "UNEB"));

        QuestionPaperId paperId = before.authoring().uploadQuestionPaper(admin, new NewQuestionPaper(details,
                ExaminationType.PAST_PAPER, Year.of(2023), pdf("papers/maths-2023-p1.pdf")));
        before.publication().submitForReview(admin, paperId.toRef());
        approveAndPublish(before, admin, paperId.toRef());
        PremiumGuideId guideId = before.authoring().createPremiumGuide(admin, new NewPremiumGuide(details, paperId,
                pdf("guides/maths-2023-p1.pdf"), pdf("guides/maths-2023-p1-preview.pdf")));
        ResourceRef guide = guideId.toRef();
        before.publication().submitForReview(admin, guide);
        before.publication().setPrice(admin, guide, PRICE); // FR-049
        approveAndPublish(before, admin, guide);

        before.authentication().register("+256700000001", PASSWORD);
        String studentToken = before.authentication().signIn("+256700000001", PASSWORD).token();
        Actor student = before.authentication().authenticate(studentToken);
        before.paymentGateway().succeeded("MTN-0001", PRICE);
        PurchaseId purchase = before.purchases().initiatePurchase(student, guide, PaymentMethod.MOBILE_MONEY);
        assertThat(before.purchases().submitPayment(student, purchase, "MTN-0001").status()).isEqualTo(PaymentStatus.COMPLETED);

        // After the restart: nothing is kept in memory any more.
        Platform after = start();

        Actor sameStudent = after.authentication().authenticate(studentToken); // SRS 7.3: the session is still valid
        assertThat(sameStudent).isEqualTo(student);
        assertThat(after.contentAccess().open(sameStudent, guide).resource()).isEqualTo(guide);
        assertThat(after.dashboard().dashboard(sameStudent).purchased()).extracting(ResourceSummary::ref).containsExactly(guide);
        assertThat(after.notifications().inbox(sameStudent)).extracting(notification -> notification.category())
                .contains(NotificationCategory.PURCHASE_CONFIRMATION);
        Actor sameAdmin = after.authentication().authenticate(after.authentication().signIn("admin@school.ug", PASSWORD).token());
        assertThat(after.transactions().allTransactions(sameAdmin)).extracting(PurchaseView::status)
                .containsExactly(PaymentStatus.COMPLETED); // FR-068
        assertThat(after.audit().entries()).extracting(AuditEntry::action) // SRS 7.3, 17.2
                .contains("PUBLISH", "SET_PRICE " + PRICE);
    }

    /** SRS 14.2 steps 32-35 for a resource already submitted for review. */
    private static void approveAndPublish(Platform platform, Actor admin, ResourceRef ref) {
        platform.publication().approve(admin, ref);
        platform.publication().confirmDistributionRights(admin, ref);
        platform.publication().publish(admin, ref);
    }

    private static DocumentFile pdf(String key) {
        return new DocumentFile(new StorageReference(key), DocumentFormat.PDF, 250_000);
    }
}
