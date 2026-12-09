package com.learningplatform.entitlements.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * The right of one user to open one premium resource (SRS 10.3: "An entitlement record determines
 * whether the user can open the guide"). It belongs to the account, not to a device, which is what lets
 * access be restored after a device change (SRS 8.4) or an app restart (SRS 7.2).
 */
public final class Entitlement {

    private final UserId user;
    private final ResourceRef resource;
    private final String sourceReference;
    private final Instant grantedAt;
    private Instant revokedAt;

    public Entitlement(UserId user, ResourceRef resource, String sourceReference, Instant grantedAt) {
        this.user = Objects.requireNonNull(user, "Entitlement must have a user");
        this.resource = Objects.requireNonNull(resource, "Entitlement must have a resource");
        this.sourceReference = Objects.requireNonNull(sourceReference, "Entitlement must name what granted it");
        if (sourceReference.isBlank()) {
            throw new IllegalArgumentException("Entitlement source reference must not be blank");
        }
        this.grantedAt = Objects.requireNonNull(grantedAt, "Entitlement must have a grant time");
    }

    /** Rebuilds an entitlement read back from storage, revoked or not (SRS 7.3). */
    public static Entitlement restore(UserId user, ResourceRef resource, String sourceReference, Instant grantedAt,
                                      Optional<Instant> revokedAt) {
        Entitlement entitlement = new Entitlement(user, resource, sourceReference, grantedAt);
        revokedAt.ifPresent(entitlement::revoke);
        return entitlement;
    }

    /** Revoking twice has no further effect. */
    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = Objects.requireNonNull(now);
        }
    }

    public boolean isActive() {
        return revokedAt == null;
    }

    public UserId user() {
        return user;
    }

    public ResourceRef resource() {
        return resource;
    }

    public String sourceReference() {
        return sourceReference;
    }

    public Instant grantedAt() {
        return grantedAt;
    }

    public Optional<Instant> revokedAt() {
        return Optional.ofNullable(revokedAt);
    }
}
