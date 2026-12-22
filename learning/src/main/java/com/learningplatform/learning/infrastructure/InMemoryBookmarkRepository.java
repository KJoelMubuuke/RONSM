package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.BookmarkRepository;
import com.learningplatform.learning.domain.Bookmark;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryBookmarkRepository implements BookmarkRepository {

    private record Key(UserId student, ResourceRef resource) { }

    private final Map<Key, Bookmark> store = new ConcurrentHashMap<>();

    @Override
    public void save(Bookmark bookmark) {
        store.put(new Key(bookmark.student(), bookmark.resource()), bookmark);
    }

    @Override
    public void delete(UserId student, ResourceRef resource) {
        store.remove(new Key(student, resource));
    }

    @Override
    public Optional<Bookmark> find(UserId student, ResourceRef resource) {
        return Optional.ofNullable(store.get(new Key(student, resource)));
    }

    @Override
    public List<Bookmark> findByStudent(UserId student) {
        return store.values().stream().filter(bookmark -> bookmark.student().equals(student)).toList();
    }

    @Override
    public void forget(UserId user) {
        store.keySet().removeIf(key -> key.student().equals(user));
    }
}
