package com.learningplatform.bootstrap;

import com.learningplatform.accounts.infrastructure.InMemoryMessageSender.SentMessage;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import com.learningplatform.curriculum.api.EducationLevelView;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectView;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.support.application.NewSupportRequest;
import com.learningplatform.support.domain.SupportCategory;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 6.1 accounts (FR-001 to FR-009), the seeded curriculum (A-01, A-05) and account-security alerts (6.9). */
class AccountJourneyTest {

    private final TestPlatform fx = new TestPlatform();
    private final Platform platform = fx.platform;

    @Test
    void aForgottenPasswordIsResetAndTheStudentIsAlerted() { // FR-003
        String oldSession = fx.token("+256700000001");

        platform.authentication().requestPasswordReset("+256700000001");
        SentMessage message = ((InMemoryMessageSender) platform.messages()).sent().getLast();
        String code = message.text().substring("Your password reset code is ".length(), message.text().indexOf(". It expires"));
        platform.authentication().resetPassword(code, "a-brand-new-password");

        assertThrows(AccessDeniedException.class, () -> platform.authentication().authenticate(oldSession));
        platform.authentication().signIn("+256700000001", "a-brand-new-password");
        assertEquals(NotificationCategory.ACCOUNT_SECURITY,
                platform.notifications().inbox(fx.student).getFirst().category());
    }

    @Test
    void theCurriculumIsSeededWithUgandanSecondaryLevelsAndCoreSubjects() { // A-01, A-05
        List<String> levels = platform.curriculum().educationLevels().stream().map(EducationLevelView::code).toList();
        assertEquals(List.of("S1", "S2", "S3", "S4", "S5", "S6"), levels);
        assertEquals(SecondaryStage.LOWER_SECONDARY, platform.curriculum().educationLevels().get(3).stage());
        assertEquals(SecondaryStage.UPPER_SECONDARY, platform.curriculum().educationLevels().get(4).stage());

        Set<String> subjects = Set.copyOf(platform.curriculum().subjects().stream().map(SubjectView::name).toList());
        assertEquals(Set.of("Mathematics", "Physics", "Chemistry", "Biology"), subjects);
    }

    @Test
    void aStudentChoosesTheirLevelAndSubjects() { // FR-004, FR-005
        platform.profiles().selectEducationLevel(fx.student, fx.curriculum.level("S4"));
        platform.profiles().selectPreferredSubjects(fx.student,
                Set.of(fx.curriculum.subject("Physics"), fx.curriculum.subject("Mathematics")));

        assertEquals(fx.curriculum.level("S4"), platform.profiles().profileOf(fx.student).educationLevel().orElseThrow());
        assertEquals(2, platform.profiles().profileOf(fx.student).preferredSubjects().size());
    }

    /** A-11, A-50: thirty days after a deletion request, nothing of the student is left in any module. */
    @Test
    void anErasedAccountLeavesNothingOfTheStudentBehind() {
        Actor student = fx.student;
        ResourceRef guide = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
        platform.entitlements().grantForPurchase(student.userId(), guide, "purchase-1");
        platform.notifications().announce(fx.admin, "Welcome", "The new term starts on Monday");
        platform.support().submit(student, new NewSupportRequest(SupportCategory.GENERAL, "Hello", null));
        platform.profiles().requestAccountDeletion(student);

        fx.clock.advance(Duration.ofDays(31));
        platform.retention().apply();

        assertThrows(AccessDeniedException.class, () -> platform.authentication().signIn("+256700000001", TestPlatform.PASSWORD));
        assertFalse(platform.entitlements().hasAccess(student.userId(), guide));
        assertEquals(List.of(), platform.notifications().inbox(student));
        assertEquals(List.of(), platform.support().myRequests(student));
        assertEquals(1, platform.notifications().inbox(fx.creator).size(), "everyone else keeps theirs");
    }
}
