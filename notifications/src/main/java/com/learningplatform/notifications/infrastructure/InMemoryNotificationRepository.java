package com.learningplatform.notifications.infrastructure;

import com.learningplatform.notifications.application.port.NotificationRepository;
import com.learningplatform.notifications.domain.Notification;
import com.learningplatform.notifications.api.NotificationId;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryNotificationRepository implements NotificationRepository {

    private final Map<NotificationId, Notification> store = new ConcurrentHashMap<>();

    @Override
    public void save(Notification notification) {
        store.put(notification.id(), notification);
    }

    @Override
    public Optional<Notification> findById(NotificationId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Notification> findByRecipient(UserId recipient) {
        return store.values().stream().filter(notification -> notification.recipient().equals(recipient)).toList();
    }

    @Override
    public void forget(UserId user) {
        store.values().removeIf(notification -> notification.recipient().equals(user));
    }
}
