package com.learningplatform.support.infrastructure;

import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.application.port.SupportRequestRepository;
import com.learningplatform.support.domain.SupportRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemorySupportRequestRepository implements SupportRequestRepository {

    private final Map<SupportRequestId, SupportRequest> store = new ConcurrentHashMap<>();

    @Override
    public void save(SupportRequest request) {
        store.put(request.id(), request);
    }

    @Override
    public Optional<SupportRequest> findById(SupportRequestId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<SupportRequest> findByRequester(UserId requester) {
        return store.values().stream().filter(request -> request.requester().equals(requester)).toList();
    }

    @Override
    public List<SupportRequest> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public void forget(UserId user) {
        store.values().removeIf(request -> request.requester().equals(user));
    }
}
