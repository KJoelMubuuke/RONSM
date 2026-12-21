package com.learningplatform.content.infrastructure;

import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.Summaries;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Instant;
import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public final class InMemoryResourceRepository implements ResourceRepository {

    private static final Comparator<Resource> NEWEST_FIRST =
            Comparator.comparing((Resource resource) -> resource.publishedAt().orElse(Instant.MIN)).reversed()
                    .thenComparing(resource -> resource.ref().id().toString());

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

    @Override
    public List<Resource> findPublished(ContentQuery query, long skip, int limit) {
        return published(query).sorted(NEWEST_FIRST).skip(skip).limit(limit).toList();
    }

    @Override
    public long countPublished(ContentQuery query) {
        return published(query).count();
    }

    @Override
    public List<Year> yearsOfPublishedPapers() {
        return published(ContentQuery.everything()).map(Summaries::of).map(ResourceSummary::year).flatMap(Optional::stream)
                .distinct().sorted(Comparator.reverseOrder()).toList();
    }

    private Stream<Resource> published(ContentQuery query) {
        return store.values().stream().filter(resource -> {
            ResourceSummary summary = Summaries.of(resource);
            return summary.isPublished() && query.matches(summary);
        });
    }
}
