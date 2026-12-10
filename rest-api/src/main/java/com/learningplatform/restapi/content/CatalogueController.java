package com.learningplatform.restapi.content;

import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.restapi.http.Fields;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Year;
import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.oneOf;

/**
 * Browsing, filtering, search and discovery (SRS 6.2-6.6, 8). Lists hold published resources only, newest first.
 * Every route needs a signed-in user (assumption A-35).
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/content")
class CatalogueController {

    private final ContentQueryService catalog;
    private final ContentAccessService access;

    CatalogueController(ContentQueryService catalog, ContentAccessService access) {
        this.catalog = catalog;
        this.access = access;
    }

    /**
     * FR-010, FR-011, FR-021, FR-031 to FR-033, FR-040, FR-053 to FR-056. Every filter is optional:
     * {@code type} (LESSON, ACADEMIC_MATERIAL, QUESTION_PAPER, PREMIUM_GUIDE), {@code educationLevelId},
     * {@code subjectId}, {@code topicId}, {@code year}, {@code examinationType} and {@code keyword}
     * (in the title or description, case ignored).
     */
    @GetMapping
    List<ContentJson.Resource> search(Actor actor,
                                      @RequestParam(required = false) String type,
                                      @RequestParam(required = false) String educationLevelId,
                                      @RequestParam(required = false) String subjectId,
                                      @RequestParam(required = false) String topicId,
                                      @RequestParam(required = false) Integer year,
                                      @RequestParam(required = false) String examinationType,
                                      @RequestParam(required = false) String keyword) {
        ContentQuery query = ContentQuery.everything();
        if (type != null) {
            query = query.ofType(oneOf(ResourceType.class, type, "type"));
        }
        if (educationLevelId != null) {
            query = query.atLevel(new EducationLevelId(id(educationLevelId, "educationLevelId")));
        }
        if (subjectId != null) {
            query = query.inSubject(new SubjectId(id(subjectId, "subjectId")));
        }
        if (topicId != null) {
            query = query.onTopic(new TopicId(id(topicId, "topicId")));
        }
        if (year != null) {
            query = query.inYear(Year.of(year));
        }
        if (examinationType != null) {
            query = query.ofExaminationType(oneOf(ExaminationType.class, examinationType, "examinationType"));
        }
        if (keyword != null && !keyword.isBlank()) {
            query = query.matching(keyword);
        }
        return json(catalog.search(query));
    }

    /** FR-057 */
    @GetMapping("/recent")
    List<ContentJson.Resource> recentlyAdded(Actor actor, @RequestParam(defaultValue = "10") int limit) {
        return json(catalog.recentlyAdded(Fields.positive(limit, "limit")));
    }

    /** FR-057 */
    @GetMapping("/featured")
    List<ContentJson.Resource> featured(Actor actor) {
        return json(catalog.featured());
    }

    /** FR-012, FR-036, FR-042: one resource's details, price included, for whoever may see it. */
    @GetMapping("/{kind}/{id}")
    ContentJson.Resource describe(Actor actor, @PathVariable String kind, @PathVariable String id) {
        return ContentJson.Resource.from(access.describe(actor, ResourcePaths.ref(kind, id)));
    }

    /** FR-039: the published guides that solve a question paper (SRS 10.2: possibly several). */
    @GetMapping("/question-papers/{id}/guides")
    List<ContentJson.Resource> guidesFor(Actor actor, @PathVariable String id) {
        return json(catalog.guidesFor(new QuestionPaperId(ResourcePaths.ref("question-papers", id).id())));
    }

    private static List<ContentJson.Resource> json(List<ResourceSummary> resources) {
        return resources.stream().map(ContentJson.Resource::from).toList();
    }
}
