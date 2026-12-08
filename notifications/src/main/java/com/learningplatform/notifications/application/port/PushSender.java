package com.learningplatform.notifications.application.port;

import com.learningplatform.notifications.domain.Notification;

/**
 * Delivers a notification to the user's devices. A Firebase Cloud Messaging adapter (SRS 9.2, 9.3)
 * replaces the in-memory one later; the adapter looks up the user's device tokens itself.
 */
@FunctionalInterface
public interface PushSender {

    void push(Notification notification);
}
