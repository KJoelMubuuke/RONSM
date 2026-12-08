package com.learningplatform.curriculum.infrastructure;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.application.port.SubjectRepository;
import com.learningplatform.curriculum.domain.Subject;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemorySubjectRepository implements SubjectRepository {

    private final Map<SubjectId, Subject> store = new ConcurrentHashMap<>();

    @Override
    public void save(Subject subject) {
        store.put(subject.id(), subject);
    }

    @Override
    public Optional<Subject> findById(SubjectId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Subject> findAll() {
        return List.copyOf(store.values());
    }
}
