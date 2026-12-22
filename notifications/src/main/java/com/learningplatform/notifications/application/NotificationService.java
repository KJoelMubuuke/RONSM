package com.learningplatform.notifications.application;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** The user's inbox and preferences, and administrator announcements (SRS 4.3 "Manage notifications", 6.9). */
public final class NotificationService {

    private final NotificationRepository notifications;
    private final PreferenceRepository preferences;
    private final Notifier notifier;
    private final AuditTrail audit;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, PreferenceRepository preferences, Notifier notifier,
                               AuditTrail audit, Clock clock) {
        this.notifications = Objects.requireNonNull(notifications);
        this.preferences = Objects.requireNonNull(preferences);
        this.notifier = Objects.requireNonNull(notifier);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Newest first. */
    public List<NotificationView> inbox(Actor actor) {
        return notifications.findByRecipient(actor.userId()).stream()
                .sorted(Comparator.comparing(Notification::createdAt).reversed())
                .map(NotificationView::of)
                .toList();
    }

    public long unreadCount(Actor actor) {
        return notifications.findByRecipient(actor.userId()).stream().filter(notification -> !notification.isRead()).count();
    }

    /** Someone else's notification is reported as not found, so ids cannot be probed. */
    public void markRead(Actor actor, NotificationId id) {
        Notification notification = notifications.findById(id)
                .filter(found -> found.recipient().equals(actor.userId()))
                .orElseThrow(() -> new NotFoundException("No notification " + id.value()));
        notification.markRead(clock.instant());
        notifications.save(notification);
    }

    public PreferencesView preferences(Actor actor) {
        return new PreferencesView(preferencesOf(actor).newContentAlerts());
    }

    /** SRS 6.9: users control optional promotional notifications. */
    public void setNewContentAlerts(Actor actor, boolean enabled) {
        NotificationPreferences wanted = preferencesOf(actor);
        wanted.setNewContentAlerts(enabled);
        preferences.save(wanted);
    }

    public void announce(Actor actor, String title, String body) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        for (NotificationPreferences user : preferences.findAll()) {
            notifier.send(user.user(), NotificationCategory.ANNOUNCEMENT, title, body, null);
        }
        audit.record(new AuditEntry(actor.userId(), "ANNOUNCE", title, clock.instant()));
    }

    private NotificationPreferences preferencesOf(Actor actor) {
        return preferences.find(actor.userId()).orElseGet(() -> new NotificationPreferences(actor.userId()));
    }

    /** A-50: the account was erased, so the user's notifications and notification choices go too. */
    public void forget(UserId user) {
        notifications.forget(user);
        preferences.forget(user);
    }
}
