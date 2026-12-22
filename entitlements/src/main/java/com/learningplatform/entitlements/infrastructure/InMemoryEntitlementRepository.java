package com.learningplatform.entitlements.infrastructure;

import com.learningplatform.entitlements.application.port.EntitlementRepository;
import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Keyed by the granting purchase, which is what makes duplicate grants impossible (FR-070). */
public final class InMemoryEntitlementRepository implements EntitlementRepository {

    private final Map<String, Entitlement> bySource = new ConcurrentHashMap<>();

    @Override
    public void save(Entitlement entitlement) {
        bySource.put(entitlement.sourceReference(), entitlement);
    }

    @Override
    public Optional<Entitlement> findBySource(String sourceReference) {
        return Optional.ofNullable(bySource.get(sourceReference));
    }

    @Override
    public List<Entitlement> findByUser(UserId user) {
        return bySource.values().stream().filter(entitlement -> entitlement.user().equals(user)).toList();
    }

    @Override
    public List<Entitlement> findByResource(ResourceRef resource) {
        return bySource.values().stream().filter(entitlement -> entitlement.resource().equals(resource)).toList();
    }

    @Override
    public void forget(UserId user) {
        bySource.values().removeIf(entitlement -> entitlement.user().equals(user));
    }
}
