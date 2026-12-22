package com.learningplatform.bootstrap;

import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender.SentMessage;
import com.learningplatform.curriculum.api.EducationLevelView;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectView;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.AccessDeniedException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
