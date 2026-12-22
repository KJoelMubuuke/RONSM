package com.learningplatform.notifications.infrastructure;

import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryPreferenceRepository implements PreferenceRepository {

    private final Map<UserId, NotificationPreferences> store = new ConcurrentHashMap<>();

    @Override
    public void save(NotificationPreferences preferences) {
        store.put(preferences.user(), preferences);
    }

    @Override
    public Optional<NotificationPreferences> find(UserId user) {
        return Optional.ofNullable(store.get(user));
    }

    @Override
    public List<NotificationPreferences> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public void forget(UserId user) {
        store.remove(user);
    }
}
