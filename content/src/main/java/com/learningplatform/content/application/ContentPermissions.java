package com.learningplatform.content.application;

import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.application.port.ResourceRepository;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;

/**
 * Who may do what with content (SRS 4.2, 4.3, 6.10, FR-018, FR-019). Kept in one place so the rules are
 * easy to find and review. The entity enforces state rules; this class enforces role rules.
 */
final class ContentPermissions {

    private ContentPermissions() {
    }

    static Resource require(ResourceRepository resources, ResourceRef ref) {
        return resources.find(ref).orElseThrow(() -> new NotFoundException("No resource " + ref));
    }

    /** FR-018, FR-037, SRS 4.2: creators and administrators upload content. */
    static void requireAuthor(Actor actor) {
        actor.requireAnyOf(Role.CONTENT_CREATOR, Role.ADMINISTRATOR);
    }

    /** SRS 4.2-4.3: administrators edit anything; a creator edits their own resource while it is a draft. */
    static void requireCanEdit(Actor actor, Resource resource) {
        if (actor.isAdministrator() || isOwnDraft(actor, resource)) {
            return;
        }
        throw new AccessDeniedException("Only an administrator, or its creator while it is a draft, may edit " + resource);
    }

    /** SRS 4.2: "Submit content for review and publication". */
    static void requireCanSubmit(Actor actor, Resource resource) {
        if (actor.isAdministrator() || isOwner(actor, resource)) {
            return;
        }
        throw new AccessDeniedException("Only its creator or an administrator may submit " + resource);
    }

    static boolean isOwner(Actor actor, Resource resource) {
        return actor.has(Role.CONTENT_CREATOR) && resource.createdBy().equals(actor.userId());
    }

    private static boolean isOwnDraft(Actor actor, Resource resource) {
        return isOwner(actor, resource) && resource.status() == PublicationStatus.DRAFT;
    }
}
