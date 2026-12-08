package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.application.port.EducationLevelRepository;
import com.learningplatform.curriculum.domain.EducationLevel;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Adapter: keeps levels in memory. A database adapter will implement the same port later. */
public final class InMemoryEducationLevelRepository implements EducationLevelRepository {

    private final Map<EducationLevelId, EducationLevel> store = new ConcurrentHashMap<>();

    @Override
    public void save(EducationLevel level) {
        store.put(level.id(), level);
    }

    @Override
    public Optional<EducationLevel> findById(EducationLevelId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<EducationLevel> findAll() {
        return List.copyOf(store.values());
    }
}
