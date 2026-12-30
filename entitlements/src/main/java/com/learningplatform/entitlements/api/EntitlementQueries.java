package com.learningplatform.entitlements.api;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Read side of entitlements: "may this user open this premium resource?" (FR-048, SRS 9.3, 17.2).
 * Kept separate from {@link EntitlementGrants} (Interface Segregation): Content and Learning only ask,
 * only Commerce grants.
 */
public interface EntitlementQueries {

    /** Whether the user bought this resource and still holds it; an archived resource stays theirs (A-18). */
    boolean hasAccess(UserId user, ResourceRef resource);

    /** Whether the user may open this premium resource now: they hold it, or it is a lesson and a pass runs (A-52). */
    boolean canOpen(UserId user, ResourceRef resource);

    /** A-52: when the user's lesson passes stop opening premium lessons, if one runs now. */
    Optional<Instant> lessonPassEnds(UserId user);

    /** Resources the user currently holds access to: their purchased library (FR-046, FR-047). */
    List<ResourceRef> resourcesOf(UserId user);

    /** Users who currently hold access to a resource (to tell them when it changes, SRS 6.9). */
    List<UserId> holdersOf(ResourceRef resource);
}
