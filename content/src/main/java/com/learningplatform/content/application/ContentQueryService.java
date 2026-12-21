package com.learningplatform.content.application;

import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Browse, filter, search and discovery (SRS 6.2-6.6, 8). Read-only: it never changes a resource. */
public final class ContentQueryService implements ContentCatalog {

    private final ResourceRepository resources;

    public ContentQueryService(ResourceRepository resources) {
        this.resources = Objects.requireNonNull(resources);
    }

    @Override
    public Optional<ResourceSummary> find(ResourceRef ref) {
        return resources.find(ref).map(Summaries::of);
    }

    /** FR-010, FR-011, FR-021, FR-031 to FR-033, FR-040, FR-053 to FR-056. */
    @Override
    public List<ResourceSummary> search(ContentQuery query) {
        return newest(query, Integer.MAX_VALUE);
    }

    /** The same search, a page at a time, so a large catalogue stays quick (NFR-002, A-48). Pages count from 1. */
    public ContentPage page(ContentQuery query, int page, int size) {
        if (page < 1) {
            throw new IllegalArgumentException("Parameter 'page' must be at least 1, not " + page);
        }
        if (size < 1 || size > ContentPage.MAX_SIZE) {
            throw new IllegalArgumentException("Parameter 'size' must be from 1 to " + ContentPage.MAX_SIZE + ", not " + size);
        }
        return new ContentPage(summaries(resources.findPublished(query, (page - 1L) * size, size)), resources.countPublished(query));
    }

    /** FR-033: the years a student can choose a question paper from, newest first. */
    public List<Year> paperYears() {
        return resources.yearsOfPublishedPapers();
    }

    /** FR-057. */
    public List<ResourceSummary> recentlyAdded(int limit) {
        return newest(ContentQuery.everything(), limit);
    }

    /** FR-057. */
    public List<ResourceSummary> featured() {
        return search(ContentQuery.everything().onlyFeatured());
    }

    /** FR-039: the guides that solve a given paper (SRS 10.2: possibly several). */
    public List<ResourceSummary> guidesFor(QuestionPaperId paper) {
        return search(ContentQuery.everything().solving(Set.of(paper)));
    }

    /** FR-058 (Could have): published resources for the student's level and preferred subjects. */
    public List<ResourceSummary> recommendedFor(EducationLevelId level, Set<SubjectId> subjects, int limit) {
        return newest(recommended(level, subjects), limit);
    }

    /** FR-058, SRS 8.1: the same, of one kind only, such as the home screen's recommended academic materials. */
    public List<ResourceSummary> recommendedFor(EducationLevelId level, Set<SubjectId> subjects, ResourceType type,
                                                int limit) {
        return newest(recommended(level, subjects).ofType(type), limit);
    }

    private static ContentQuery recommended(EducationLevelId level, Set<SubjectId> subjects) {
        return ContentQuery.everything().atLevel(level).inAnyOf(subjects);
    }

    /** A creator's own work in every status, most recently changed first. */
    public List<ResourceSummary> authoredBy(Actor actor) {
        return resources.findAll().stream()
                .filter(resource -> resource.createdBy().equals(actor.userId()))
                .sorted(Comparator.comparing(Resource::updatedAt).reversed())
                .map(Summaries::of)
                .toList();
    }

    private List<ResourceSummary> newest(ContentQuery query, int limit) {
        return summaries(resources.findPublished(query, 0, limit));
    }

    private static List<ResourceSummary> summaries(List<Resource> found) {
        return found.stream().map(Summaries::of).toList();
    }
}
