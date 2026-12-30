package com.learningplatform.content.application;

import com.learningplatform.content.api.ManagedResource;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.application.port.ReviewPolicy;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.EventPublisher;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Review, publication and pricing (SRS 6.10, 14.1, 14.2, FR-019, FR-049, FR-057).
 * Every step is audited (SRS 7.3). Publishing and archiving are announced as events (SRS 6.9).
 */
public final class PublicationService {

    private final ResourceRepository resources;
    private final ReviewPolicy reviewPolicy;
    private final EventPublisher events;
    private final AuditTrail audit;
    private final Clock clock;

    public PublicationService(ResourceRepository resources, ReviewPolicy reviewPolicy, EventPublisher events, AuditTrail audit,
                              Clock clock) {
        this.resources = Objects.requireNonNull(resources);
        this.reviewPolicy = Objects.requireNonNull(reviewPolicy);
        this.events = Objects.requireNonNull(events);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    /** SRS 4.2: the creator (or an administrator) sends a draft to review. */
    public void submitForReview(Actor actor, ResourceRef ref) {
        Resource resource = ContentPermissions.require(resources, ref);
        ContentPermissions.requireCanSubmit(actor, resource);
        resource.submitForReview();
        save(actor, resource, "SUBMIT_FOR_REVIEW");
        if (resource.ref().type() == ResourceType.PREMIUM_GUIDE && !reviewPolicy.premiumGuideReviewRequired()) {
            resource.approve(); // A-42: the administrators turned review off for premium guides
            save(actor, resource, "APPROVE_WITHOUT_REVIEW");
        }
    }

    /** A-42: whether premium guides wait for review before they may be published. */
    public boolean premiumGuideReviewRequired(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return reviewPolicy.premiumGuideReviewRequired();
    }

    /** A-42: administrators turn review of premium guides on or off; audited. */
    public void requirePremiumGuideReview(Actor actor, boolean required) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        reviewPolicy.requirePremiumGuideReview(required);
        audit.record(new AuditEntry(actor.userId(), "SET_PREMIUM_GUIDE_REVIEW", required ? "on" : "off", clock.instant()));
    }

    /** FR-019. */
    public void approve(Actor actor, ResourceRef ref) {
        asAdministrator(actor, ref, "APPROVE", Resource::approve);
    }

    public void requestChanges(Actor actor, ResourceRef ref) {
        asAdministrator(actor, ref, "REQUEST_CHANGES", Resource::requestChanges);
    }

    /** SRS 16.1, FR-038. */
    public void confirmDistributionRights(Actor actor, ResourceRef ref) {
        asAdministrator(actor, ref, "CONFIRM_RIGHTS", resource -> resource.confirmDistributionRights(clock.instant()));
    }

    public void publish(Actor actor, ResourceRef ref) {
        Instant now = clock.instant();
        Resource resource = asAdministrator(actor, ref, "PUBLISH", found -> found.publish(now));
        events.publish(new ResourcePublished(resource.ref(), resource.details().title(), now));
    }

    public void archive(Actor actor, ResourceRef ref) {
        Instant now = clock.instant();
        Resource resource = asAdministrator(actor, ref, "ARCHIVE", found -> found.archive(now));
        events.publish(new ResourceArchived(resource.ref(), resource.details().title(), now));
    }

    /** FR-049. */
    public void setPrice(Actor actor, ResourceRef ref, Money price) {
        asAdministrator(actor, ref, "SET_PRICE " + price, resource -> resource.setPrice(price, clock.instant()));
    }

    /** @param price the price, or null for a lesson, which a lesson pass opens (A-52) */
    public void makePremium(Actor actor, ResourceRef ref, Money price) {
        asAdministrator(actor, ref, price == null ? "MAKE_PREMIUM" : "MAKE_PREMIUM " + price,
                resource -> resource.makePremium(price, clock.instant()));
    }

    public void makeFree(Actor actor, ResourceRef ref) {
        asAdministrator(actor, ref, "MAKE_FREE", resource -> resource.makeFree(clock.instant()));
    }

    /** FR-057. */
    public void setFeatured(Actor actor, ResourceRef ref, boolean featured) {
        asAdministrator(actor, ref, featured ? "FEATURE" : "UNFEATURE", resource -> resource.setFeatured(featured));
    }

    /** SRS 14.1: what is waiting for an administrator's review, oldest first. */
    public List<ResourceSummary> reviewQueue(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return resources.findAll().stream()
                .filter(resource -> resource.status() == PublicationStatus.SUBMITTED_FOR_REVIEW)
                .sorted(Comparator.comparing(Resource::updatedAt))
                .map(Summaries::of)
                .toList();
    }

    /**
     * SRS 6.10, 14.1: every resource, of one type or all, in one status or all, most recently changed first: each
     * section of the dashboard lists its own.
     */
    public List<ManagedResource> managed(Actor actor, Optional<ResourceType> type, Optional<PublicationStatus> status) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return resources.findAll().stream()
                .filter(resource -> type.map(wanted -> resource.ref().type() == wanted).orElse(true))
                .filter(resource -> status.map(wanted -> resource.status() == wanted).orElse(true))
                .sorted(Comparator.comparing(Resource::updatedAt).reversed())
                .map(PublicationService::managed)
                .toList();
    }

    /** SRS 6.10, 16.1: one resource, whatever its status, for its review and management. */
    public ManagedResource managed(Actor actor, ResourceRef ref) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return managed(ContentPermissions.require(resources, ref));
    }

    private static ManagedResource managed(Resource resource) {
        return new ManagedResource(Summaries.of(resource), resource.details().source().origin(),
                resource.distributionRightsConfirmed());
    }

    private Resource asAdministrator(Actor actor, ResourceRef ref, String action, Consumer<Resource> change) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Resource resource = ContentPermissions.require(resources, ref);
        change.accept(resource);
        save(actor, resource, action);
        return resource;
    }

    private void save(Actor actor, Resource resource, String action) {
        resources.save(resource);
        audit.record(new AuditEntry(actor.userId(), action, resource.ref().toString(), clock.instant()));
    }
}
