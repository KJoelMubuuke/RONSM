package com.learningplatform.notifications.infrastructure;

import com.learningplatform.notifications.application.port.PushSender;
import com.learningplatform.notifications.domain.Notification;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Keeps pushed notifications in memory instead of sending them, for tests, the demo and debugging. */
public final class RecordingPushSender implements PushSender {

    private final List<Notification> sent = new CopyOnWriteArrayList<>();

    @Override
    public void push(Notification notification) {
        sent.add(notification);
    }

    public List<Notification> sent() {
        return List.copyOf(sent);
    }
}
