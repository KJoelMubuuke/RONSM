package com.learningplatform.learning.application;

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

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Test double for the Content module's catalogue. */
final class StubCatalog implements ContentCatalog {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final Map<ResourceRef, ResourceSummary> resources = new HashMap<>();

    /** A published free lesson of the given length. */
    ResourceRef lesson(String title, Duration duration) {
        return add(ResourceType.LESSON, title, PublicationStatus.PUBLISHED, AccessLevel.FREE, duration);
    }

    ResourceRef add(ResourceType type, String title, PublicationStatus status, AccessLevel accessLevel) {
        return add(type, title, status, accessLevel, null);
    }

    void archive(ResourceRef ref) {
        ResourceSummary old = resources.get(ref);
        put(ref, old.title(), PublicationStatus.ARCHIVED, old.accessLevel(), old.duration().orElse(null));
    }

    private ResourceRef add(ResourceType type, String title, PublicationStatus status, AccessLevel accessLevel,
                            Duration duration) {
        ResourceRef ref = new ResourceRef(type, UUID.randomUUID());
        put(ref, title, status, accessLevel, duration);
        return ref;
    }

    private void put(ResourceRef ref, String title, PublicationStatus status, AccessLevel accessLevel, Duration duration) {
        Optional<Money> price = accessLevel == AccessLevel.PREMIUM ? Optional.of(Money.of(5000, "UGX")) : Optional.empty();
        resources.put(ref, new ResourceSummary(ref, title, "", status, EducationLevelId.generate(), SubjectId.generate(),
                Optional.empty(), accessLevel, price, "Original", Optional.of(PUBLISHED_AT), PUBLISHED_AT, false,
                ref.type() != ResourceType.LESSON, Optional.ofNullable(duration), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), false, Optional.empty(), false));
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
