package com.learningplatform.bootstrap;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.SecuritySettings;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import com.learningplatform.accounts.infrastructure.InMemoryPasswordResetTokenRepository;
import com.learningplatform.accounts.infrastructure.InMemorySessionRepository;
import com.learningplatform.accounts.infrastructure.InMemoryUserAccountRepository;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.accounts.infrastructure.SecureRandomTokenGenerator;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.TransactionAdminService;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.commerce.infrastructure.InMemoryPurchaseRepository;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentAuthoringService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.application.PublicationService;
import com.learningplatform.content.infrastructure.InMemoryResourceRepository;
import com.learningplatform.curriculum.application.CurriculumService;
import com.learningplatform.curriculum.infrastructure.InMemoryEducationLevelRepository;
import com.learningplatform.curriculum.infrastructure.InMemorySubjectRepository;
import com.learningplatform.curriculum.infrastructure.InMemoryTopicRepository;
import com.learningplatform.entitlements.application.EntitlementService;
import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.learning.application.DashboardService;
import com.learningplatform.learning.application.LibraryService;
import com.learningplatform.learning.application.ProgressService;
import com.learningplatform.learning.application.UsageReportService;
import com.learningplatform.learning.infrastructure.InMemoryAccessLog;
import com.learningplatform.learning.infrastructure.InMemoryBookmarkRepository;
import com.learningplatform.learning.infrastructure.InMemoryLessonProgressRepository;
import com.learningplatform.notifications.application.NotificationEventHandlers;
import com.learningplatform.notifications.application.NotificationService;
import com.learningplatform.notifications.application.Notifier;
import com.learningplatform.notifications.infrastructure.InMemoryNotificationRepository;
import com.learningplatform.notifications.infrastructure.InMemoryPreferenceRepository;
import com.learningplatform.notifications.infrastructure.RecordingPushSender;
import com.learningplatform.support.application.SupportService;
import com.learningplatform.support.infrastructure.InMemorySupportRequestRepository;

import java.time.Clock;

/**
 * The composition root: the one place that knows every module, picks the adapters and connects modules
 * through events. Everything a delivery layer (REST controllers, an admin web app) needs is a component here.
 * <p>
 * To move to a database or a real payment provider, change only the adapter chosen in {@link #inMemory};
 * no module changes (Dependency Inversion).
 */
public record Platform(
        InMemoryEventBus events,
        InMemoryAuditTrail audit,
        // Accounts (SRS 6.1)
        AuthenticationService authentication,
        ProfileService profiles,
        InMemoryMessageSender messages,
        // Curriculum (FR-027, SRS 6.10)
        CurriculumService curriculum,
        // Content (SRS 6.2-6.6, 6.10)
        ContentAuthoringService authoring,
        PublicationService publication,
        ContentAccessService contentAccess,
        ContentQueryService catalog,
        // Entitlements (SRS 10.3)
        EntitlementService entitlements,
        // Commerce (SRS 6.8, 12)
        PurchaseService purchases,
        TransactionAdminService transactions,
        FakePaymentGateway paymentGateway,
        // Learning (SRS 6.7)
        ProgressService progress,
        LibraryService library,
        DashboardService dashboard,
        UsageReportService usage,
        // Support (FR-052, FR-071)
        SupportService support,
        // Notifications (SRS 6.9)
        NotificationService notifications,
        RecordingPushSender push) {

    /** Production password hashing (PBKDF2, 600 000 iterations). */
    public static Platform inMemory(Clock clock) {
        return inMemory(clock, new Pbkdf2PasswordHasher());
    }

    public static Platform inMemory(Clock clock, PasswordHasher passwordHasher) {
        InMemoryEventBus events = new InMemoryEventBus();
        InMemoryAuditTrail audit = new InMemoryAuditTrail();

        // Stable modules first: they depend on nothing but the shared kernel.
        CurriculumService curriculum = new CurriculumService(new InMemoryEducationLevelRepository(),
                new InMemorySubjectRepository(), new InMemoryTopicRepository(), audit, clock);
        EntitlementService entitlements = new EntitlementService(new InMemoryEntitlementRepository(), clock);

        InMemoryUserAccountRepository accounts = new InMemoryUserAccountRepository();
        InMemorySessionRepository sessions = new InMemorySessionRepository();
        InMemoryMessageSender messages = new InMemoryMessageSender();
        AuthenticationService authentication = new AuthenticationService(accounts, sessions,
                new InMemoryPasswordResetTokenRepository(), passwordHasher, new SecureRandomTokenGenerator(), messages,
                events, SecuritySettings.defaults(), clock);
        ProfileService profiles = new ProfileService(accounts, sessions, curriculum, audit, clock);

        InMemoryResourceRepository resources = new InMemoryResourceRepository();
        ContentAuthoringService authoring = new ContentAuthoringService(resources, curriculum, audit, clock);
        PublicationService publication = new PublicationService(resources, events, audit, clock);
        ContentAccessService contentAccess = new ContentAccessService(resources, entitlements, events, clock);
        ContentQueryService catalog = new ContentQueryService(resources);

        InMemoryPurchaseRepository purchaseRecords = new InMemoryPurchaseRepository();
        FakePaymentGateway paymentGateway = new FakePaymentGateway();
        PurchaseService purchases = new PurchaseService(purchaseRecords, paymentGateway, catalog, entitlements,
                entitlements, events, clock);
        TransactionAdminService transactions = new TransactionAdminService(purchaseRecords, entitlements, audit, clock);

        InMemoryAccessLog accessLog = new InMemoryAccessLog();
        ProgressService progress = new ProgressService(accessLog, new InMemoryLessonProgressRepository(), catalog, clock);
        LibraryService library = new LibraryService(new InMemoryBookmarkRepository(), catalog, entitlements, clock);
        DashboardService dashboard = new DashboardService(progress, library);
        UsageReportService usage = new UsageReportService(accessLog, catalog);

        SupportService support = new SupportService(new InMemorySupportRequestRepository(), catalog, audit, clock);

        InMemoryNotificationRepository notificationRecords = new InMemoryNotificationRepository();
        InMemoryPreferenceRepository preferences = new InMemoryPreferenceRepository();
        RecordingPushSender push = new RecordingPushSender();
        Notifier notifier = new Notifier(notificationRecords, preferences, push, clock);
        NotificationEventHandlers handlers = new NotificationEventHandlers(notifier, preferences, catalog, entitlements);
        NotificationService notifications = new NotificationService(notificationRecords, preferences, notifier, audit, clock);

        // Every event connection between modules, in one list: who reacts to what.
        events.subscribe(UserRegistered.class, handlers::onUserRegistered);
        events.subscribe(PasswordChanged.class, handlers::onPasswordChanged);
        events.subscribe(ResourcePublished.class, handlers::onResourcePublished);
        events.subscribe(ResourceArchived.class, handlers::onResourceArchived);
        events.subscribe(ResourceAccessed.class, progress::recordAccess);
        events.subscribe(PurchaseCompleted.class, handlers::onPurchaseCompleted);

        return new Platform(events, audit, authentication, profiles, messages, curriculum, authoring, publication,
                contentAccess, catalog, entitlements, purchases, transactions, paymentGateway, progress, library,
                dashboard, usage, support, notifications, push);
    }
}
