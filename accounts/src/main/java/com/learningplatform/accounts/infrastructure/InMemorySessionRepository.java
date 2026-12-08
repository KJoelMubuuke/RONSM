package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.SessionRepository;
import com.learningplatform.accounts.domain.Session;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemorySessionRepository implements SessionRepository {

    private final Map<String, Session> store = new ConcurrentHashMap<>();

    @Override
    public void save(Session session) {
        store.put(session.token(), session);
    }

    @Override
    public Optional<Session> findByToken(String token) {
        return Optional.ofNullable(store.get(token));
    }

    @Override
    public List<Session> findByUser(UserId user) {
        return store.values().stream().filter(session -> session.user().equals(user)).toList();
    }
}
