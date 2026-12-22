package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.PasswordResetTokenRepository;
import com.learningplatform.accounts.domain.PasswordResetToken;

import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryPasswordResetTokenRepository implements PasswordResetTokenRepository {

    private final Map<String, PasswordResetToken> store = new ConcurrentHashMap<>();

    @Override
    public void save(PasswordResetToken token) {
        store.put(token.code(), token);
    }

    @Override
    public Optional<PasswordResetToken> findByCode(String code) {
        return Optional.ofNullable(store.get(code));
    }

    @Override
    public int countExpiringAfter(UserId user, Instant moment) {
        return (int) store.values().stream()
                .filter(token -> token.user().equals(user) && token.expiresAt().isAfter(moment)).count();
    }
}
