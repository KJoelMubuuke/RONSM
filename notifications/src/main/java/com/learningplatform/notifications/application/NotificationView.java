package com.learningplatform.notifications.application;

import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.domain.NotificationId;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Instant;
import java.util.Optional;

public record NotificationView(NotificationId id, NotificationCategory category, String title, String body,
                               Optional<ResourceRef> about, Instant createdAt, boolean read) {

    static NotificationView of(Notification notification) {
        return new NotificationView(notification.id(), notification.category(), notification.title(),
                notification.body(), notification.about(), notification.createdAt(), notification.isRead());
    }
}
