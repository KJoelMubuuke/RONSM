package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.port.FailedSignInRepository;
import com.learningplatform.accounts.application.port.PasswordResetTokenRepository;
import com.learningplatform.accounts.application.port.SessionRepository;
import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.infrastructure.InMemoryFailedSignInRepository;
import com.learningplatform.accounts.infrastructure.InMemoryPasswordResetTokenRepository;
import com.learningplatform.accounts.infrastructure.InMemorySessionRepository;
import com.learningplatform.accounts.infrastructure.InMemoryUserAccountRepository;
import com.learningplatform.accounts.infrastructure.JdbcFailedSignInRepository;
import com.learningplatform.accounts.infrastructure.JdbcPasswordResetTokenRepository;
import com.learningplatform.accounts.infrastructure.JdbcSessionRepository;
import com.learningplatform.accounts.infrastructure.JdbcUserAccountRepository;
import com.learningplatform.commerce.application.port.LessonPassPrices;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.infrastructure.InMemoryLessonPassPrices;
import com.learningplatform.commerce.infrastructure.InMemoryPurchaseRepository;
import com.learningplatform.commerce.infrastructure.JdbcLessonPassPrices;
import com.learningplatform.commerce.infrastructure.JdbcPurchaseRepository;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.application.port.ReviewPolicy;
import com.learningplatform.content.infrastructure.InMemoryResourceRepository;
import com.learningplatform.content.infrastructure.InMemoryReviewPolicy;
import com.learningplatform.content.infrastructure.JdbcResourceRepository;
import com.learningplatform.content.infrastructure.JdbcReviewPolicy;
import com.learningplatform.curriculum.application.port.EducationLevelRepository;
import com.learningplatform.curriculum.application.port.SubjectRepository;
import com.learningplatform.curriculum.application.port.TopicRepository;
import com.learningplatform.curriculum.infrastructure.InMemoryEducationLevelRepository;
import com.learningplatform.curriculum.infrastructure.InMemorySubjectRepository;
import com.learningplatform.curriculum.infrastructure.InMemoryTopicRepository;
import com.learningplatform.curriculum.infrastructure.JdbcEducationLevelRepository;
import com.learningplatform.curriculum.infrastructure.JdbcSubjectRepository;
import com.learningplatform.curriculum.infrastructure.JdbcTopicRepository;
import com.learningplatform.entitlements.application.port.EntitlementRepository;
import com.learningplatform.entitlements.application.port.LessonPassRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.entitlements.infrastructure.JdbcEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.JdbcLessonPassRepository;
import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.learning.application.port.BookmarkRepository;
import com.learningplatform.learning.application.port.LessonProgressRepository;
import com.learningplatform.learning.infrastructure.InMemoryAccessLog;
import com.learningplatform.learning.infrastructure.InMemoryBookmarkRepository;
import com.learningplatform.learning.infrastructure.InMemoryLessonProgressRepository;
import com.learningplatform.learning.infrastructure.JdbcAccessLog;
import com.learningplatform.learning.infrastructure.JdbcBookmarkRepository;
import com.learningplatform.learning.infrastructure.JdbcLessonProgressRepository;
import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.infrastructure.InMemoryNotificationRepository;
import com.learningplatform.notifications.infrastructure.InMemoryPreferenceRepository;
import com.learningplatform.notifications.infrastructure.JdbcNotificationRepository;
import com.learningplatform.notifications.infrastructure.JdbcPreferenceRepository;
import com.learningplatform.support.application.port.SupportRequestRepository;
import com.learningplatform.support.infrastructure.InMemorySupportRequestRepository;
import com.learningplatform.support.infrastructure.JdbcSupportRequestRepository;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;

/**
 * Where every module keeps its data: one store per repository port, and the audit trail. The composition
 * root picks one, so no module knows whether it runs in memory or on PostgreSQL (Dependency Inversion).
 */
public record Storage(
        // Curriculum
        EducationLevelRepository educationLevels,
        SubjectRepository subjects,
        TopicRepository topics,
        // Entitlements
        EntitlementRepository entitlements,
        LessonPassRepository lessonPasses,
        // Accounts
        UserAccountRepository accounts,
        SessionRepository sessions,
        PasswordResetTokenRepository resetTokens,
        FailedSignInRepository failedSignIns,
        // Content
        ResourceRepository resources,
        ReviewPolicy reviewPolicy,
        // Commerce
        PurchaseRepository purchases,
        LessonPassPrices lessonPassPrices,
        // Learning
        AccessLog accessLog,
        BookmarkRepository bookmarks,
        LessonProgressRepository lessonProgress,
        // Support
        SupportRequestRepository supportRequests,
        // Notifications
        NotificationRepository notifications,
        PreferenceRepository preferences,
        // Platform: the audit trail (SRS 7.3, 17.2)
        AuditLog audit) {

    /** Everything in memory, lost when the application stops: for tests and demonstrations. */
    public static Storage inMemory() {
        return new Storage(
                new InMemoryEducationLevelRepository(), new InMemorySubjectRepository(), new InMemoryTopicRepository(),
                new InMemoryEntitlementRepository(), new InMemoryLessonPassRepository(),
                new InMemoryUserAccountRepository(), new InMemorySessionRepository(), new InMemoryPasswordResetTokenRepository(),
                new InMemoryFailedSignInRepository(),
                new InMemoryResourceRepository(), new InMemoryReviewPolicy(),
                new InMemoryPurchaseRepository(), new InMemoryLessonPassPrices(),
                new InMemoryAccessLog(), new InMemoryBookmarkRepository(), new InMemoryLessonProgressRepository(),
                new InMemorySupportRequestRepository(),
                new InMemoryNotificationRepository(), new InMemoryPreferenceRepository(),
                new InMemoryAuditTrail());
    }

    /**
     * Everything in PostgreSQL, one schema per module (SRS 7.3: data survives a restart). The schemas must
     * already be migrated, see {@link DatabaseMigrations#migrate}.
     */
    public static Storage postgres(DataSource dataSource) {
        JdbcClient jdbc = JdbcClient.create(dataSource);
        return new Storage(
                new JdbcEducationLevelRepository(jdbc), new JdbcSubjectRepository(jdbc), new JdbcTopicRepository(jdbc),
                new JdbcEntitlementRepository(jdbc), new JdbcLessonPassRepository(jdbc),
                new JdbcUserAccountRepository(jdbc), new JdbcSessionRepository(jdbc), new JdbcPasswordResetTokenRepository(jdbc),
                new JdbcFailedSignInRepository(jdbc),
                new JdbcResourceRepository(jdbc), new JdbcReviewPolicy(jdbc),
                new JdbcPurchaseRepository(jdbc), new JdbcLessonPassPrices(jdbc),
                new JdbcAccessLog(jdbc), new JdbcBookmarkRepository(jdbc), new JdbcLessonProgressRepository(jdbc),
                new JdbcSupportRequestRepository(jdbc),
                new JdbcNotificationRepository(jdbc), new JdbcPreferenceRepository(jdbc),
                new JdbcAuditTrail(jdbc));
    }
}
