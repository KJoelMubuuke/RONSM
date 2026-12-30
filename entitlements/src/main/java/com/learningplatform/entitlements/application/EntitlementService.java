package com.learningplatform.entitlements.application;

import com.learningplatform.entitlements.api.EntitlementGrants;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.entitlements.application.port.EntitlementRepository;
import com.learningplatform.entitlements.application.port.LessonPassRepository;
import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.entitlements.domain.LessonPass;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Who may open which premium resource: what each student bought (SRS 10.3), and the lesson passes that open every
 * premium lesson for a time (A-52).
 */
public final class EntitlementService implements EntitlementQueries, EntitlementGrants {

    private final EntitlementRepository entitlements;
    private final LessonPassRepository passes;
    private final Clock clock;

    public EntitlementService(EntitlementRepository entitlements, LessonPassRepository passes, Clock clock) {
        this.entitlements = Objects.requireNonNull(entitlements);
        this.passes = Objects.requireNonNull(passes);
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
    public void grantLessonPass(UserId user, Duration length, String purchaseReference) {
        if (passes.findBySource(purchaseReference).isPresent()) {
            return; // FR-070: this purchase already added its pass
        }
        Instant now = clock.instant();
        Instant starts = lessonPassEnds(user).orElse(now);
        passes.save(new LessonPass(user, purchaseReference, starts, starts.plus(length)));
    }

    @Override
    public void revokeForPurchase(String purchaseReference) {
        Optional<Entitlement> entitlement = entitlements.findBySource(purchaseReference);
        if (entitlement.isPresent()) {
            entitlement.get().revoke(clock.instant());
            entitlements.save(entitlement.get());
            return;
        }
        LessonPass pass = passes.findBySource(purchaseReference)
                .orElseThrow(() -> new NotFoundException("No entitlement was granted by " + purchaseReference));
        pass.revoke(clock.instant());
        passes.save(pass);
    }

    @Override
    public boolean hasAccess(UserId user, ResourceRef resource) {
        return entitlements.findByUser(user).stream()
                .anyMatch(entitlement -> entitlement.isActive() && entitlement.resource().equals(resource));
    }

    @Override
    public boolean canOpen(UserId user, ResourceRef resource) {
        return hasAccess(user, resource)
                || resource.type() == ResourceType.LESSON && lessonPassEnds(user).isPresent();
    }

    /** The end of the run of passes that covers now: each pass bought while another ran starts when that one ends. */
    @Override
    public Optional<Instant> lessonPassEnds(UserId user) {
        Instant now = clock.instant();
        List<LessonPass> active = passes.findByUser(user).stream()
                .filter(LessonPass::isActive)
                .sorted(Comparator.comparing(LessonPass::startsAt))
                .toList();
        Instant ends = null;
        for (LessonPass pass : active) {
            if (ends == null ? pass.covers(now) : !pass.startsAt().isAfter(ends)) {
                ends = ends == null || pass.endsAt().isAfter(ends) ? pass.endsAt() : ends;
            }
        }
        return Optional.ofNullable(ends);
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

    /** A-50: removes the user's access to paid resources and their lesson passes when their account is erased. */
    public void forget(UserId user) {
        entitlements.forget(user);
        passes.forget(user);
    }
}
