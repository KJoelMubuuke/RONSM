package com.learningplatform.entitlements.application;

import com.learningplatform.entitlements.api.EntitlementGrants;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.entitlements.application.port.EntitlementRepository;
import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

public final class EntitlementService implements EntitlementQueries, EntitlementGrants {

    private final EntitlementRepository entitlements;
    private final Clock clock;

    public EntitlementService(EntitlementRepository entitlements, Clock clock) {
        this.entitlements = Objects.requireNonNull(entitlements);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void grantForPurchase(UserId user, ResourceRef resource, String purchaseReference) {
        if (entitlements.findBySource(purchaseReference).isPresent()) {
            return; // FR-070: this purchase already granted access
        }
        entitlements.save(new Entitlement(user, resource, purchaseReference, clock.instant()));
    }

    @Override
    public void revokeForPurchase(String purchaseReference) {
        Entitlement entitlement = entitlements.findBySource(purchaseReference)
                .orElseThrow(() -> new NotFoundException("No entitlement was granted by " + purchaseReference));
        entitlement.revoke(clock.instant());
        entitlements.save(entitlement);
    }

    @Override
    public boolean hasAccess(UserId user, ResourceRef resource) {
        return entitlements.findByUser(user).stream()
                .anyMatch(entitlement -> entitlement.isActive() && entitlement.resource().equals(resource));
    }

    @Override
    public List<ResourceRef> resourcesOf(UserId user) {
        return entitlements.findByUser(user).stream()
                .filter(Entitlement::isActive)
                .map(Entitlement::resource)
                .distinct()
                .toList();
    }

    @Override
    public List<UserId> holdersOf(ResourceRef resource) {
        return entitlements.findByResource(resource).stream()
                .filter(Entitlement::isActive)
                .map(Entitlement::user)
                .distinct()
                .toList();
    }

    /** A-50: the account was erased, so the user's access to paid resources goes too; commerce keeps the purchase record. */
    public void forget(UserId user) {
        entitlements.forget(user);
    }
}
