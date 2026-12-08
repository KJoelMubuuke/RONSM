package com.learningplatform.notifications.application;

import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.application.port.PushSender;
import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.domain.NotificationId;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Clock;
import java.util.Objects;

/** The single path every notification takes: check preferences, store in the inbox, push. */
public final class Notifier {

    private final NotificationRepository notifications;
    private final PreferenceRepository preferences;
    private final PushSender push;
    private final Clock clock;

    public Notifier(NotificationRepository notifications, PreferenceRepository preferences, PushSender push, Clock clock) {
        this.notifications = Objects.requireNonNull(notifications);
        this.preferences = Objects.requireNonNull(preferences);
        this.push = Objects.requireNonNull(push);
        this.clock = Objects.requireNonNull(clock);
    }

    /** {@code about} may be null. Promotional notifications are dropped for users who did not opt in. */
    void send(UserId recipient, NotificationCategory category, String title, String body, ResourceRef about) {
        NotificationPreferences wanted = preferences.find(recipient).orElseGet(() -> new NotificationPreferences(recipient));
        if (!wanted.allows(category)) {
            return;
        }
        Notification notification = new Notification(NotificationId.generate(), recipient, category, title, body, about,
                clock.instant());
        notifications.save(notification);
        push.push(notification);
    }
}
