package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.LessonProgressRepository;
import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryLessonProgressRepository implements LessonProgressRepository {

    private record Key(UserId student, ResourceRef lesson) { }

    private final Map<Key, LessonProgress> store = new ConcurrentHashMap<>();

    @Override
    public void save(LessonProgress progress) {
        store.put(new Key(progress.student(), progress.lesson()), progress);
    }

    @Override
    public Optional<LessonProgress> find(UserId student, ResourceRef lesson) {
        return Optional.ofNullable(store.get(new Key(student, lesson)));
    }

    @Override
    public void forget(UserId user) {
        store.keySet().removeIf(key -> key.student().equals(user));
    }
}
