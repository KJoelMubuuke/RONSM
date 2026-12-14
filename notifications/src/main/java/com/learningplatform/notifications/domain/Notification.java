package com.learningplatform.notifications.domain;

import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** One message in a user's inbox, also pushed to their device (SRS 6.9, 10.1 "Notification records"). */
public final class Notification {

    private final NotificationId id;
    private final UserId recipient;
    private final NotificationCategory category;
    private final String title;
    private final String body;
    private final ResourceRef about;
    private final Instant createdAt;
    private Instant readAt;

    /** {@code about} may be null when the notification is not about a resource. */
    public Notification(NotificationId id, UserId recipient, NotificationCategory category, String title, String body,
                        ResourceRef about, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.recipient = Objects.requireNonNull(recipient, "recipient must not be null");
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.title = requireText(title, "title");
        this.body = requireText(body, "body");
        this.about = about;
        this.createdAt = Objects.requireNonNull(createdAt, "time must not be null");
    }

    /** Rebuilds a notification read back from storage, read or not (SRS 7.3). {@code about} may be null. */
    public static Notification restore(NotificationId id, UserId recipient, NotificationCategory category, String title,
                                       String body, ResourceRef about, Instant createdAt, Optional<Instant> readAt) {
        Notification notification = new Notification(id, recipient, category, title, body, about, createdAt);
        notification.readAt = readAt.orElse(null);
        return notification;
    }

    private static String requireText(String value, String what) {
        Objects.requireNonNull(value, what + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("A notification " + what + " must not be blank");
        }
        return value.strip();
    }

    /** Reading again keeps the first read time. */
    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = Objects.requireNonNull(now, "time must not be null");
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    public NotificationId id() {
        return id;
    }

    public UserId recipient() {
        return recipient;
    }

    public NotificationCategory category() {
        return category;
    }

    public String title() {
        return title;
    }

    public String body() {
        return body;
    }

    public Optional<ResourceRef> about() {
        return Optional.ofNullable(about);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Optional<Instant> readAt() {
        return Optional.ofNullable(readAt);
    }
}
