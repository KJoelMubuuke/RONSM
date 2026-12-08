package com.learningplatform.notifications.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The user's inbox and preferences, and administrator announcements (SRS 4.3, 6.9). */
class NotificationServiceTest {

    private final NotificationsFixture fx = new NotificationsFixture();
    private final NotificationService notifications = fx.notifications;

    private void securityAlertFor(com.learningplatform.sharedkernel.Actor actor) {
        fx.later();
        fx.handlers.onPasswordChanged(new PasswordChanged(actor.userId(), fx.clock.instant()));
    }

    @Test
    void anAnnouncementReachesEveryRegisteredUser() { // SRS 6.9 "platform announcements"
        notifications.announce(fx.admin, "Exam season", "New past papers every week");

        assertEquals(List.of(NotificationCategory.ANNOUNCEMENT), fx.inboxCategories(fx.student));
        assertEquals(List.of(NotificationCategory.ANNOUNCEMENT), fx.inboxCategories(fx.otherStudent));
        assertEquals("ANNOUNCE", fx.audit.getFirst().action());
    }

    @Test
    void onlyAdministratorsAnnounce() { // SRS 4.3 "Manage notifications"
        assertThrows(AccessDeniedException.class, () -> notifications.announce(fx.student, "Hi", "Hello"));
    }

    @Test
    void theInboxIsNewestFirstAndPersonal() {
        securityAlertFor(fx.student);
        fx.later();
        notifications.announce(fx.admin, "Exam season", "New past papers every week");
        securityAlertFor(fx.otherStudent);

        assertEquals(List.of(NotificationCategory.ANNOUNCEMENT, NotificationCategory.ACCOUNT_SECURITY),
                fx.inboxCategories(fx.student));
    }

    @Test
    void aUserMarksANotificationRead() {
        securityAlertFor(fx.student);
        NotificationView alert = notifications.inbox(fx.student).getFirst();
        assertEquals(1, notifications.unreadCount(fx.student));

        notifications.markRead(fx.student, alert.id());

        assertTrue(notifications.inbox(fx.student).getFirst().read());
        assertEquals(0, notifications.unreadCount(fx.student));
    }

    @Test
    void nobodyElseCanMarkMyNotificationRead() {
        securityAlertFor(fx.student);
        NotificationView alert = notifications.inbox(fx.student).getFirst();

        assertThrows(NotFoundException.class, () -> notifications.markRead(fx.otherStudent, alert.id()));
        assertFalse(notifications.inbox(fx.student).getFirst().read());
    }

    @Test
    void newContentAlertsAreOffUntilTheUserTurnsThemOn() { // A-33
        assertFalse(notifications.preferences(fx.student).newContentAlerts());

        notifications.setNewContentAlerts(fx.student, true);
        assertTrue(notifications.preferences(fx.student).newContentAlerts());

        notifications.setNewContentAlerts(fx.student, false);
        assertFalse(notifications.preferences(fx.student).newContentAlerts());
    }
}
