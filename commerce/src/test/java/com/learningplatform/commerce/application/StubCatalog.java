package com.learningplatform.commerce.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Test double for the Content module: just enough catalogue to sell from. */
final class StubCatalog implements ContentCatalog {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final Map<ResourceRef, ResourceSummary> resources = new HashMap<>();

    ResourceRef add(PublicationStatus status, AccessLevel accessLevel, Money price) {
        return add(ResourceType.PREMIUM_GUIDE, status, accessLevel, price);
    }

    ResourceRef add(ResourceType type, PublicationStatus status, AccessLevel accessLevel, Money price) {
        ResourceRef ref = new ResourceRef(type, UUID.randomUUID());
        put(ref, status, accessLevel, price);
        return ref;
    }

    /** Simulates an administrator changing the price (FR-049). */
    void changePrice(ResourceRef ref, Money price) {
        ResourceSummary old = resources.get(ref);
        put(ref, old.status(), old.accessLevel(), price);
    }

    private void put(ResourceRef ref, PublicationStatus status, AccessLevel accessLevel, Money price) {
        resources.put(ref, new ResourceSummary(ref, "Guide " + ref.id(), "", status, EducationLevelId.generate(),
                SubjectId.generate(), Optional.empty(), accessLevel, Optional.ofNullable(price), "UNEB",
                Optional.of(PUBLISHED_AT), PUBLISHED_AT, false, true, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty(), false));
    }

    @Override
    public Optional<ResourceSummary> find(ResourceRef ref) {
        return Optional.ofNullable(resources.get(ref));
    }

    @Override
    public List<ResourceSummary> search(ContentQuery query) {
        return resources.values().stream().filter(ResourceSummary::isPublished).filter(query::matches).toList();
    }
}
