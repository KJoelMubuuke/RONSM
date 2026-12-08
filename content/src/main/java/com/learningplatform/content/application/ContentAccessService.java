package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.EventPublisher;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

/**
 * Opening and downloading resources. The single place where premium access is checked on the server
 * (FR-048, SRS 7.3, 9.3, 17.2). Who sees what:
 * <ul>
 *     <li>administrators: everything, in any status (review and preview, SRS 14.2 step 33);</li>
 *     <li>a creator: their own resources in any status;</li>
 *     <li>everyone else: published free resources, published premium resources they are entitled to,
 *     and archived resources they had bought (FR-047, assumption A-18).</li>
 * </ul>
 */
public final class ContentAccessService {

    private final ResourceRepository resources;
    private final EntitlementQueries entitlements;
    private final EventPublisher events;
    private final Clock clock;

    public ContentAccessService(ResourceRepository resources, EntitlementQueries entitlements, EventPublisher events,
                                Clock clock) {
        this.resources = Objects.requireNonNull(resources);
        this.entitlements = Objects.requireNonNull(entitlements);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    /** FR-013, FR-024, FR-034: play a lesson or view a document. */
    public ContentDelivery open(Actor actor, ResourceRef ref) {
        Resource resource = accessible(actor, ref);
        recordAccess(actor, resource);
        return new ContentDelivery(resource.ref(), resource.contentLocation(), resource.isDownloadable());
    }

    /** FR-025, FR-035, SRS 7.6, 13: download for offline use, where the resource type allows it. */
    public ContentDelivery download(Actor actor, ResourceRef ref) {
        Resource resource = accessible(actor, ref);
        if (!resource.isDownloadable()) {
            throw new AccessDeniedException(resource + " is streamed and cannot be downloaded");
        }
        recordAccess(actor, resource);
        return new ContentDelivery(resource.ref(), resource.contentLocation(), true);
    }

    /** FR-043, SRS 11.1: the free sample of a published premium guide, if it has one. */
    public Optional<StorageReference> preview(ResourceRef ref) {
        return resources.find(ref)
                .filter(resource -> resource.status() == PublicationStatus.PUBLISHED)
                .filter(PremiumGuide.class::isInstance)
                .map(PremiumGuide.class::cast)
                .flatMap(PremiumGuide::previewLocation);
    }

    private Resource accessible(Actor actor, ResourceRef ref) {
        Resource resource = ContentPermissions.require(resources, ref);
        if (actor.isAdministrator() || ContentPermissions.isOwner(actor, resource)) {
            return resource;
        }
        boolean entitled = entitlements.hasAccess(actor.userId(), ref);
        return switch (resource.status()) {
            case PUBLISHED -> {
                if (resource.accessLevel() == AccessLevel.FREE || entitled) {
                    yield resource;
                }
                throw new AccessDeniedException("A purchase is required to open " + resource);
            }
            case ARCHIVED -> {
                if (entitled) {
                    yield resource;
                }
                throw new NotFoundException("No resource " + ref);
            }
            // Unpublished work is invisible, so students cannot even learn that it exists.
            case DRAFT, SUBMITTED_FOR_REVIEW, APPROVED -> throw new NotFoundException("No resource " + ref);
        };
    }

    private void recordAccess(Actor actor, Resource resource) {
        if (actor.has(Role.STUDENT)) {
            events.publish(new ResourceAccessed(actor.userId(), resource.ref(), clock.instant()));
        }
    }
}
