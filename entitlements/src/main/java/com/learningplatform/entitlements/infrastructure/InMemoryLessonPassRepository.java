package com.learningplatform.entitlements.infrastructure;

import com.learningplatform.entitlements.application.port.LessonPassRepository;
import com.learningplatform.entitlements.domain.LessonPass;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Keyed by the purchase that paid for each pass, so one payment never adds two (FR-070). */
public final class InMemoryLessonPassRepository implements LessonPassRepository {

    private final Map<String, LessonPass> bySource = new ConcurrentHashMap<>();

    @Override
    public void save(LessonPass pass) {
        bySource.put(pass.sourceReference(), pass);
    }

    @Override
    public Optional<LessonPass> findBySource(String sourceReference) {
        return Optional.ofNullable(bySource.get(sourceReference));
    }

    @Override
    public List<LessonPass> findByUser(UserId user) {
        return bySource.values().stream().filter(pass -> pass.user().equals(user)).toList();
    }

    @Override
    public void forget(UserId user) {
        bySource.values().removeIf(pass -> pass.user().equals(user));
    }
}
