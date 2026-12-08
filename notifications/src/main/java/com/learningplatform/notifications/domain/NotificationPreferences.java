package com.learningplatform.notifications.domain;

import com.learningplatform.sharedkernel.UserId;

import java.util.Objects;

/** What one user agreed to receive. Only promotional notifications can be switched off (SRS 6.9, A-33). */
public final class NotificationPreferences {

    private final UserId user;
    private boolean newContentAlerts;

    /** New users have promotional alerts off until they choose otherwise (opt-in). */
    public NotificationPreferences(UserId user) {
        this.user = Objects.requireNonNull(user, "user must not be null");
    }

    public boolean allows(NotificationCategory category) {
        return !category.isPromotional() || newContentAlerts;
    }

    public void setNewContentAlerts(boolean enabled) {
        this.newContentAlerts = enabled;
    }

    public UserId user() {
        return user;
    }

    public boolean newContentAlerts() {
        return newContentAlerts;
    }
}
