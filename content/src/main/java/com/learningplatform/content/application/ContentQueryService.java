package com.learningplatform.content.application;

import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Browse, filter, search and discovery (SRS 6.2-6.6, 8). Read-only: it never changes a resource. */
public final class ContentQueryService implements ContentCatalog {

    private static final Comparator<ResourceSummary> NEWEST_FIRST =
            Comparator.comparing((ResourceSummary summary) -> summary.publishedAt().orElse(Instant.MIN)).reversed();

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
        return published().filter(query::matches).sorted(NEWEST_FIRST).toList();
    }

    /** FR-057. */
    public List<ResourceSummary> recentlyAdded(int limit) {
        return published().sorted(NEWEST_FIRST).limit(limit).toList();
    }

    /** FR-057. */
    public List<ResourceSummary> featured() {
        return published().filter(ResourceSummary::featured).sorted(NEWEST_FIRST).toList();
    }

    /** FR-039: the guides that solve a given paper (SRS 10.2: possibly several). */
    public List<ResourceSummary> guidesFor(QuestionPaperId paper) {
        return resources.findAll().stream()
                .filter(PremiumGuide.class::isInstance)
                .map(PremiumGuide.class::cast)
                .filter(guide -> guide.questionPaper().map(paper::equals).orElse(false))
                .map(Summaries::of)
                .filter(ResourceSummary::isPublished)
                .sorted(NEWEST_FIRST)
                .toList();
    }

    /** FR-058 (Could have): published resources for the student's level and preferred subjects. */
    public List<ResourceSummary> recommendedFor(EducationLevelId level, Set<SubjectId> subjects, int limit) {
        return recommended(level, subjects).limit(limit).toList();
    }

    /** FR-058, SRS 8.1: the same, of one kind only, such as the home screen's recommended academic materials. */
    public List<ResourceSummary> recommendedFor(EducationLevelId level, Set<SubjectId> subjects, ResourceType type,
                                                int limit) {
        return recommended(level, subjects).filter(summary -> summary.ref().type() == type).limit(limit).toList();
    }

    private Stream<ResourceSummary> recommended(EducationLevelId level, Set<SubjectId> subjects) {
        return published()
                .filter(summary -> summary.educationLevel().equals(level) && subjects.contains(summary.subject()))
                .sorted(NEWEST_FIRST);
    }

    /** A creator's own work in every status, most recently changed first. */
    public List<ResourceSummary> authoredBy(Actor actor) {
        return resources.findAll().stream()
                .filter(resource -> resource.createdBy().equals(actor.userId()))
                .sorted(Comparator.comparing(Resource::updatedAt).reversed())
                .map(Summaries::of)
                .toList();
    }

    private Stream<ResourceSummary> published() {
        return resources.findAll().stream().map(Summaries::of).filter(ResourceSummary::isPublished);
    }
}
