package com.learningplatform.bootstrap.storage;

import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.domain.NotificationId;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.notifications.infrastructure.JdbcNotificationRepository;
import com.learningplatform.notifications.infrastructure.JdbcPreferenceRepository;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Notification records and preferences in PostgreSQL (SRS 6.9, 10.1, FR-067, A-33, A-34). */
class PostgresNotificationsStorageTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");

    private final UserId user = UserId.generate();

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Nested
    class Notifications {

        private final JdbcNotificationRepository notifications = new JdbcNotificationRepository(TestDatabase.jdbc());

        private Notification newContent(UserId recipient) {
            return new Notification(NotificationId.generate(), recipient, NotificationCategory.NEW_CONTENT, "New lesson",
                    "Ohm's law is now available", new ResourceRef(ResourceType.LESSON, UUID.randomUUID()), NOW);
        }

        @Test
        void aNotificationComesBackWithEveryField() {
            Notification notification = newContent(user);

            notifications.save(notification);

            assertThat(notifications.findById(notification.id())).get().usingRecursiveComparison().isEqualTo(notification);
        }

        @Test
        void aNotificationNotAboutAResourceComesBack() {
            Notification notification = new Notification(NotificationId.generate(), user, NotificationCategory.ANNOUNCEMENT,
                    "Maintenance", "The app is offline on Sunday", null, NOW);

            notifications.save(notification);

            assertThat(notifications.findById(notification.id())).get().usingRecursiveComparison().isEqualTo(notification);
        }

        @Test
        void readingIsKept() {
            Notification notification = newContent(user);
            notifications.save(notification);

            notification.markRead(NOW.plusSeconds(60));
            notifications.save(notification);

            assertThat(notifications.findById(notification.id())).get().usingRecursiveComparison().isEqualTo(notification);
            assertThat(notifications.findByRecipient(user)).hasSize(1);
        }

        @Test
        void notificationsAreFoundByRecipient() {
            Notification first = newContent(user);
            Notification second = newContent(user);
            notifications.save(first);
            notifications.save(second);
            notifications.save(newContent(UserId.generate()));

            assertThat(notifications.findByRecipient(user)).usingRecursiveFieldByFieldElementComparator()
                    .containsExactlyInAnyOrder(first, second);
        }

        @Test
        void anUnknownIdFindsNothing() {
            assertThat(notifications.findById(NotificationId.generate())).isEmpty();
        }
    }

    /** A-33: only promotional alerts can be switched off. A-34: one entry per registered user. */
    @Nested
    class Preferences {

        private final JdbcPreferenceRepository preferences = new JdbcPreferenceRepository(TestDatabase.jdbc());

        @Test
        void preferencesComeBackAndAChoiceIsKept() {
            NotificationPreferences chosen = new NotificationPreferences(user);
            preferences.save(chosen);
            assertThat(preferences.find(user)).get().usingRecursiveComparison().isEqualTo(chosen);

            chosen.setNewContentAlerts(true);
            preferences.save(chosen);

            assertThat(preferences.find(user)).get().usingRecursiveComparison().isEqualTo(chosen);
        }

        @Test
        void everyUsersPreferencesAreListed() {
            NotificationPreferences mine = new NotificationPreferences(user);
            NotificationPreferences theirs = new NotificationPreferences(UserId.generate());
            theirs.setNewContentAlerts(true);
            preferences.save(mine);
            preferences.save(theirs);

            assertThat(preferences.findAll()).usingRecursiveFieldByFieldElementComparator()
                    .containsExactlyInAnyOrder(mine, theirs);
            assertThat(preferences.find(UserId.generate())).isEmpty();
        }
    }
}
