package com.learningplatform.notifications.domain;

import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofHours(1));
    private static final UserId USER = UserId.generate();

    private static Notification announcement() {
        return new Notification(NotificationId.generate(), USER, NotificationCategory.ANNOUNCEMENT,
                "Maintenance", "The app is offline on Sunday 02:00-03:00", null, NOW);
    }

    @Test
    void aNewNotificationIsUnread() {
        Notification notification = announcement();

        assertFalse(notification.isRead());
        assertEquals(Optional.empty(), notification.about());
    }

    @Test
    void readingIsRecordedOnceAtTheFirstTime() {
        Notification notification = announcement();

        notification.markRead(NOW);
        notification.markRead(LATER);

        assertTrue(notification.isRead());
        assertEquals(Optional.of(NOW), notification.readAt());
    }

    @Test
    void aNotificationNeedsATitleAndABody() {
        assertThrows(IllegalArgumentException.class, () -> new Notification(NotificationId.generate(), USER,
                NotificationCategory.ANNOUNCEMENT, " ", "Body", null, NOW));
        assertThrows(IllegalArgumentException.class, () -> new Notification(NotificationId.generate(), USER,
                NotificationCategory.ANNOUNCEMENT, "Title", "", null, NOW));
    }

    @Test
    void onlyNewContentAlertsArePromotional() { // SRS 6.9, A-33
        assertTrue(NotificationCategory.NEW_CONTENT.isPromotional());
        assertFalse(NotificationCategory.ANNOUNCEMENT.isPromotional());
        assertFalse(NotificationCategory.PURCHASE_CONFIRMATION.isPromotional());
        assertFalse(NotificationCategory.ACCOUNT_SECURITY.isPromotional());
        assertFalse(NotificationCategory.PURCHASED_RESOURCE_CHANGE.isPromotional());
    }

    /** SRS 7.3, 10.1: a notification read back from storage keeps whether, and when, it was read. */
    @Test
    void aStoredNotificationIsRestoredWithItsReadTime() {
        NotificationId id = NotificationId.generate();

        Notification read = Notification.restore(id, USER, NotificationCategory.ANNOUNCEMENT, "Maintenance",
                "The app is offline on Sunday", null, NOW, Optional.of(LATER));
        Notification unread = Notification.restore(NotificationId.generate(), USER, NotificationCategory.ANNOUNCEMENT,
                "Maintenance", "The app is offline on Sunday", null, NOW, Optional.empty());

        assertEquals(id, read.id());
        assertEquals("Maintenance", read.title());
        assertTrue(read.isRead());
        assertEquals(Optional.of(LATER), read.readAt());
        read.markRead(LATER.plusSeconds(60));
        assertEquals(Optional.of(LATER), read.readAt()); // the first read time is kept
        assertFalse(unread.isRead());
    }
}
