package com.learningplatform.bootstrap;

import com.learningplatform.accounts.api.AccountErased;
import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.accounts.application.AccountRetention;
import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.SecuritySettings;
import com.learningplatform.accounts.application.SignInLimit;
import com.learningplatform.accounts.application.SignInLimiter;
import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.accounts.infrastructure.SecureRandomTokenGenerator;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.application.LessonPassPricing;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.TransactionAdminService;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentAuthoringService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.content.application.PublicationService;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.curriculum.application.CurriculumService;
import com.learningplatform.entitlements.application.EntitlementService;
import com.learningplatform.learning.application.DashboardService;
import com.learningplatform.learning.application.LibraryService;
import com.learningplatform.learning.application.ProgressService;
import com.learningplatform.learning.application.UsageReportService;
import com.learningplatform.learning.application.port.AccessLog;
import com.learningplatform.notifications.application.NotificationEventHandlers;
import com.learningplatform.notifications.application.NotificationService;
import com.learningplatform.notifications.application.Notifier;
import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.infrastructure.RecordingPushSender;
import com.learningplatform.support.application.SupportService;

import java.time.Clock;

/**
 * The composition root: the one place that knows every module, picks the adapters and connects modules
 * through events. Everything a delivery layer (REST controllers, an admin web app) needs is a component here.
 * <p>
 * Where data is kept is chosen by the {@link Storage} passed to {@link #create}: in memory or PostgreSQL.
 * To move to a real payment provider, change only the adapter chosen here; no module changes (Dependency Inversion).
 */
public record Platform(
        InMemoryEventBus events,
        AuditLog audit,
        // Accounts (SRS 6.1)
        AuthenticationService authentication,
        ProfileService profiles,
        AccountRetention retention,
        MessageSender messages,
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
        LessonPassPricing lessonPassPricing,
        TransactionAdminService transactions,
        FakePaymentGateway paymentGateway,
        PaymentProviders paymentProviders,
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

    /** Everything in memory, with production password hashing (PBKDF2, 600 000 iterations). */
    public static Platform inMemory(Clock clock) {
        return inMemory(clock, new Pbkdf2PasswordHasher());
    }

    public static Platform inMemory(Clock clock, PasswordHasher passwordHasher) {
        return create(clock, passwordHasher, Storage.inMemory());
    }

    public static Platform create(Clock clock, PasswordHasher passwordHasher, Storage storage) {
        return create(clock, passwordHasher, storage, new InMemoryMessageSender(), SecuritySettings.defaults());
    }

    /** With the way messages reach users and the security settings chosen by the configuration (SRS 15, A-49). */
    public static Platform create(Clock clock, PasswordHasher passwordHasher, Storage storage, MessageSender messages,
                                  SecuritySettings security) {
        InMemoryEventBus events = new InMemoryEventBus();
        AuditLog audit = storage.audit();

        // Stable modules first: they depend on nothing but the shared kernel.
        CurriculumService curriculum = new CurriculumService(storage.educationLevels(), storage.subjects(),
                storage.topics(), audit, clock);
        EntitlementService entitlements = new EntitlementService(storage.entitlements(), storage.lessonPasses(), clock);

        AuthenticationService authentication = new AuthenticationService(storage.accounts(), storage.sessions(),
                storage.resetTokens(), passwordHasher, new SecureRandomTokenGenerator(), messages,
                events, security,
                new SignInLimiter(storage.failedSignIns(), SignInLimit.defaults(), clock), clock);
        ProfileService profiles = new ProfileService(storage.accounts(), storage.sessions(), curriculum, audit, clock);
        AccountRetention retention = new AccountRetention(storage.accounts(), storage.failedSignIns(), messages, events, clock);

        ResourceRepository resources = storage.resources();
        ContentAuthoringService authoring = new ContentAuthoringService(resources, curriculum, audit, clock);
        PublicationService publication = new PublicationService(resources, storage.reviewPolicy(), events, audit, clock);
        ContentAccessService contentAccess = new ContentAccessService(resources, entitlements, events, clock);
        ContentQueryService catalog = new ContentQueryService(resources);

        PurchaseRepository purchaseRecords = storage.purchases();
        FakePaymentGateway paymentGateway = new FakePaymentGateway();
        PaymentProviders paymentProviders = new PaymentProviders(paymentGateway, PaymentProviderCatalogue.prefixes());
        PurchaseService purchases = new PurchaseService(purchaseRecords, paymentProviders, catalog,
                storage.lessonPassPrices(), entitlements, entitlements, events, clock);
        LessonPassPricing lessonPassPricing = new LessonPassPricing(storage.lessonPassPrices(), audit, clock);
        TransactionAdminService transactions = new TransactionAdminService(purchaseRecords, entitlements, audit, clock);

        AccessLog accessLog = storage.accessLog();
        ProgressService progress = new ProgressService(accessLog, storage.lessonProgress(), catalog, clock);
        LibraryService library = new LibraryService(storage.bookmarks(), catalog, entitlements, clock);
        DashboardService dashboard = new DashboardService(progress, library);
        UsageReportService usage = new UsageReportService(accessLog, catalog);

        SupportService support = new SupportService(storage.supportRequests(), catalog, audit, clock);

        NotificationRepository notificationRecords = storage.notifications();
        PreferenceRepository preferences = storage.preferences();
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
        // A-50: an erased account leaves nothing behind in any module (commerce keeps the purchase record).
        events.subscribe(AccountErased.class, event -> progress.forget(event.user()));
        events.subscribe(AccountErased.class, event -> library.forget(event.user()));
        events.subscribe(AccountErased.class, event -> entitlements.forget(event.user()));
        events.subscribe(AccountErased.class, event -> support.forget(event.user()));
        events.subscribe(AccountErased.class, event -> notifications.forget(event.user()));

        return new Platform(events, audit, authentication, profiles, retention, messages, curriculum, authoring, publication,
                contentAccess, catalog, entitlements, purchases, lessonPassPricing, transactions, paymentGateway, paymentProviders, progress, library,
                dashboard, usage, support, notifications, push);
    }
}
