package com.learningplatform.notifications.application;

import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.entitlements.application.EntitlementService;
import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.infrastructure.InMemoryNotificationRepository;
import com.learningplatform.notifications.infrastructure.InMemoryPreferenceRepository;
import com.learningplatform.notifications.infrastructure.RecordingPushSender;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class NotificationsFixture {

    final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T08:00:00Z"));
    final List<AuditEntry> audit = new ArrayList<>();
    final RecordingPushSender push = new RecordingPushSender();
    final EntitlementService entitlements = new EntitlementService(new InMemoryEntitlementRepository(), new InMemoryLessonPassRepository(), clock);
    final ResourceRef guide = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    final ContentCatalog catalog = new ContentCatalog() {
        @Override
        public Optional<ResourceSummary> find(ResourceRef ref) {
            return Optional.of(new ResourceSummary(ref, "Maths 2023 solutions", "", PublicationStatus.PUBLISHED,
                    EducationLevelId.generate(), SubjectId.generate(), Optional.empty(), AccessLevel.PREMIUM,
                    Optional.of(Money.of(5000, "UGX")), "Original", Optional.of(clock.instant()), clock.instant(),
                    false, true, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                    Optional.empty(), false, Optional.empty(), false));
        }

        @Override
        public List<ResourceSummary> search(ContentQuery query) {
            return List.of();
        }
    };

    private final InMemoryNotificationRepository notificationRepository = new InMemoryNotificationRepository();
    private final InMemoryPreferenceRepository preferenceRepository = new InMemoryPreferenceRepository();
    private final Notifier notifier = new Notifier(notificationRepository, preferenceRepository, push, clock);

    final NotificationEventHandlers handlers = new NotificationEventHandlers(notifier, preferenceRepository, catalog,
            entitlements);
    final NotificationService notifications = new NotificationService(notificationRepository, preferenceRepository,
            notifier, audit::add, clock);

    final Actor student = registered(Role.STUDENT);
    final Actor otherStudent = registered(Role.STUDENT);
    final Actor admin = registered(Role.ADMINISTRATOR);

    /** Accounts publishes UserRegistered for every new account. */
    Actor registered(Role role) {
        Actor actor = new Actor(UserId.generate(), role);
        handlers.onUserRegistered(new UserRegistered(actor.userId(), clock.instant()));
        return actor;
    }

    List<NotificationCategory> inboxCategories(Actor actor) {
        return notifications.inbox(actor).stream().map(NotificationView::category).toList();
    }

    void later() {
        clock.advance(Duration.ofMinutes(1));
    }
}
