package com.learningplatform.content.infrastructure;

import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.ResourceRef;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryResourceRepository implements ResourceRepository {

    private final Map<ResourceRef, Resource> store = new ConcurrentHashMap<>();

    @Override
    public void save(Resource resource) {
        store.put(resource.ref(), resource);
    }

    @Override
    public Optional<Resource> find(ResourceRef ref) {
        return Optional.ofNullable(store.get(ref));
    }

    @Override
    public List<Resource> findAll() {
        return List.copyOf(store.values());
    }
}
