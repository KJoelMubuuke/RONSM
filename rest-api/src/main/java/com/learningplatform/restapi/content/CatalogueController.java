package com.learningplatform.restapi.content;

import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.ContentAccessService;
import com.learningplatform.content.application.ContentPage;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.restapi.http.Fields;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Year;
import java.util.List;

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

    /** FR-010, FR-011, FR-021, FR-031 to FR-033, FR-039, FR-040, FR-053 to FR-056: every match. */
    @GetMapping
    List<ContentJson.Resource> search(Actor actor, CatalogueFilters filters) {
        return json(catalog.search(filters.toQuery()));
    }

    /** The same search, a page at a time and with the number of matches (NFR-002, A-48). Pages count from 1. */
    @GetMapping("/page")
    ContentJson.Page page(Actor actor, CatalogueFilters filters, @RequestParam(defaultValue = "1") int page,
                          @RequestParam(defaultValue = "20") int size) {
        ContentPage found = catalog.page(filters.toQuery(), page, size);
        return new ContentJson.Page(json(found.items()), found.total(), page, size);
    }

    /** FR-033: the years that have a published question paper, newest first. */
    @GetMapping("/question-papers/years")
    List<Integer> paperYears(Actor actor) {
        return catalog.paperYears().stream().map(Year::getValue).toList();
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
