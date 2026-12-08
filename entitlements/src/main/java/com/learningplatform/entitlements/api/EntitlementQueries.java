package com.learningplatform.entitlements.api;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;

/**
 * Read side of entitlements: "may this user open this premium resource?" (FR-048, SRS 9.3, 17.2).
 * Kept separate from {@link EntitlementGrants} (Interface Segregation): Content and Learning only ask,
 * only Commerce grants.
 */
public interface EntitlementQueries {

    boolean hasAccess(UserId user, ResourceRef resource);

    /** Resources the user currently holds access to: their purchased library (FR-046, FR-047). */
    List<ResourceRef> resourcesOf(UserId user);

    /** Users who currently hold access to a resource (to tell them when it changes, SRS 6.9). */
    List<UserId> holdersOf(ResourceRef resource);
}
