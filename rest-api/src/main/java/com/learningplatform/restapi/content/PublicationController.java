package com.learningplatform.restapi.content;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.application.PublicationService;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ResourceType;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

import static com.learningplatform.restapi.http.Fields.oneOf;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * Review, publication, pricing and featuring (SRS 6.10, 14.1, 14.2, FR-019, FR-038, FR-049, FR-057). Each step is
 * one POST to {@code /api/content/{kind}/{id}/<step>} with no body. A step the resource's status does not allow is
 * 409; every step is audited (SRS 7.3).
 */
@RestController
@Transactional // one request, one transaction: a request that fails part-way keeps none of its changes
@RequestMapping("/api/content")
class PublicationController {

    /** {@code price} is required for PREMIUM and ignored for FREE. */
    public record AccessChoice(String accessLevel, ContentJson.Price price) {
    }

    public record Featured(Boolean featured) {
    }

    private final PublicationService publication;

    PublicationController(PublicationService publication) {
        this.publication = publication;
    }

    /** SRS 4.2: its creator or an administrator sends a draft to review. */
    @PostMapping("/{kind}/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submit(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.submitForReview(actor, ResourcePaths.ref(kind, id));
    }

    /** FR-019 */
    @PostMapping("/{kind}/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.approve(actor, ResourcePaths.ref(kind, id));
    }

    /** FR-019: back to its creator as a draft. */
    @PostMapping("/{kind}/{id}/request-changes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void requestChanges(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.requestChanges(actor, ResourcePaths.ref(kind, id));
    }

    /** SRS 16.1, FR-038: needed before publishing. */
    @PostMapping("/{kind}/{id}/confirm-rights")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmRights(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.confirmDistributionRights(actor, ResourcePaths.ref(kind, id));
    }

    @PostMapping("/{kind}/{id}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void publish(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.publish(actor, ResourcePaths.ref(kind, id));
    }

    /** FR-047, A-18: those who bought it keep it. */
    @PostMapping("/{kind}/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(Actor actor, @PathVariable String kind, @PathVariable String id) {
        publication.archive(actor, ResourcePaths.ref(kind, id));
    }

    /** FR-049 */
    @PutMapping("/{kind}/{id}/price")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setPrice(Actor actor, @PathVariable String kind, @PathVariable String id, @RequestBody ContentJson.Price body) {
        publication.setPrice(actor, ResourcePaths.ref(kind, id), body.toMoney("price"));
    }

    /** FR-020, FR-028, FR-049: free, or premium at a price; a premium lesson has none, a lesson pass opens it (A-52). */
    @PutMapping("/{kind}/{id}/access")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setAccess(Actor actor, @PathVariable String kind, @PathVariable String id, @RequestBody AccessChoice body) {
        switch (oneOf(AccessLevel.class, body.accessLevel(), "accessLevel")) {
            case FREE -> publication.makeFree(actor, ResourcePaths.ref(kind, id));
            case PREMIUM -> publication.makePremium(actor, ResourcePaths.ref(kind, id),
                    body.price() == null ? null : body.price().toMoney("price"));
        }
    }

    /** FR-057 */
    @PutMapping("/{kind}/{id}/featured")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setFeatured(Actor actor, @PathVariable String kind, @PathVariable String id, @RequestBody Featured body) {
        publication.setFeatured(actor, ResourcePaths.ref(kind, id), required(body.featured(), "featured"));
    }

    /** SRS 14.1: what waits for an administrator's review, oldest first. */
    @GetMapping("/review-queue")
    List<ContentJson.Resource> reviewQueue(Actor actor) {
        return publication.reviewQueue(actor).stream().map(ContentJson.Resource::from).toList();
    }

    /**
     * SRS 6.10, 14.1: every resource in any status, most recently changed first, for administrators. {@code type}
     * (LESSON, ACADEMIC_MATERIAL, QUESTION_PAPER, PREMIUM_GUIDE) and {@code status} (DRAFT, SUBMITTED_FOR_REVIEW,
     * APPROVED, PUBLISHED, ARCHIVED) narrow the list.
     */
    @GetMapping("/manage")
    List<ContentJson.Managed> managed(Actor actor,
                                      @RequestParam(required = false) String type,
                                      @RequestParam(required = false) String status) {
        return publication.managed(actor,
                        Optional.ofNullable(type).map(value -> oneOf(ResourceType.class, value, "type")),
                        Optional.ofNullable(status).map(value -> oneOf(PublicationStatus.class, value, "status")))
                .stream().map(ContentJson.Managed::from).toList();
    }

    /** SRS 6.10, 16.1: one resource in any status, with its origin and whether its distribution rights are confirmed. */
    @GetMapping("/manage/{kind}/{id}")
    ContentJson.Managed managedResource(Actor actor, @PathVariable String kind, @PathVariable String id) {
        return ContentJson.Managed.from(publication.managed(actor, ResourcePaths.ref(kind, id)));
    }
}
