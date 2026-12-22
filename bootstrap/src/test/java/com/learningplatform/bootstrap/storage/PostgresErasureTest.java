package com.learningplatform.bootstrap.storage;

import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.entitlements.infrastructure.JdbcEntitlementRepository;
import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.learning.domain.Bookmark;
import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.learning.infrastructure.JdbcAccessLog;
import com.learningplatform.learning.infrastructure.JdbcBookmarkRepository;
import com.learningplatform.learning.infrastructure.JdbcLessonProgressRepository;
import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.domain.NotificationId;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.notifications.infrastructure.JdbcNotificationRepository;
import com.learningplatform.notifications.infrastructure.JdbcPreferenceRepository;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.domain.SupportCategory;
import com.learningplatform.support.domain.SupportRequest;
import com.learningplatform.support.domain.SupportRequestId;
import com.learningplatform.support.infrastructure.JdbcSupportRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** A-50: when an account is erased, each module removes from PostgreSQL what it keeps for that user, and only that. */
class PostgresErasureTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");

    private final UserId erased = UserId.generate();
    private final UserId kept = UserId.generate();
    private final ResourceRef lesson = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Test
    void learningForgetsTheStudentsHistoryProgressAndSavedItems() {
        JdbcAccessLog log = new JdbcAccessLog(TestDatabase.jdbc());
        JdbcLessonProgressRepository progress = new JdbcLessonProgressRepository(TestDatabase.jdbc());
        JdbcBookmarkRepository bookmarks = new JdbcBookmarkRepository(TestDatabase.jdbc());
        for (UserId student : List.of(erased, kept)) {
            log.append(new AccessRecord(student, lesson, NOW));
            progress.save(new LessonProgress(student, lesson, NOW));
            bookmarks.save(new Bookmark(student, lesson, NOW));
        }

        log.forget(erased);
        progress.forget(erased);
        bookmarks.forget(erased);

        assertThat(log.findByStudent(erased)).isEmpty();
        assertThat(progress.find(erased, lesson)).isEmpty();
        assertThat(bookmarks.findByStudent(erased)).isEmpty();
        assertThat(log.findByStudent(kept)).hasSize(1);
        assertThat(progress.find(kept, lesson)).isPresent();
        assertThat(bookmarks.findByStudent(kept)).hasSize(1);
    }

    @Test
    void notificationsForgetTheUsersMessagesAndChoices() {
        JdbcNotificationRepository notifications = new JdbcNotificationRepository(TestDatabase.jdbc());
        JdbcPreferenceRepository preferences = new JdbcPreferenceRepository(TestDatabase.jdbc());
        for (UserId user : List.of(erased, kept)) {
            notifications.save(new Notification(NotificationId.generate(), user, NotificationCategory.ANNOUNCEMENT,
                    "Welcome", "Hello", null, NOW));
            preferences.save(new NotificationPreferences(user));
        }

        notifications.forget(erased);
        preferences.forget(erased);

        assertThat(notifications.findByRecipient(erased)).isEmpty();
        assertThat(preferences.find(erased)).isEmpty();
        assertThat(notifications.findByRecipient(kept)).hasSize(1);
        assertThat(preferences.find(kept)).isPresent();
    }

    @Test
    void supportForgetsTheUsersRequests() {
        JdbcSupportRequestRepository requests = new JdbcSupportRequestRepository(TestDatabase.jdbc());
        for (UserId user : List.of(erased, kept)) {
            requests.save(new SupportRequest(SupportRequestId.generate(), user, SupportCategory.GENERAL, "Hello", null, NOW));
        }

        requests.forget(erased);

        assertThat(requests.findByRequester(erased)).isEmpty();
        assertThat(requests.findByRequester(kept)).hasSize(1);
    }

    @Test
    void entitlementsForgetTheUsersAccess() {
        JdbcEntitlementRepository entitlements = new JdbcEntitlementRepository(TestDatabase.jdbc());
        entitlements.save(new Entitlement(erased, lesson, "purchase-1", NOW));
        entitlements.save(new Entitlement(kept, lesson, "purchase-2", NOW));

        entitlements.forget(erased);

        assertThat(entitlements.findByUser(erased)).isEmpty();
        assertThat(entitlements.findByUser(kept)).hasSize(1);
    }
}
