package com.learningplatform.entitlements.application;

import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntitlementServiceTest {

    private static final ResourceRef GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
    private static final ResourceRef OTHER_GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    private final InMemoryEntitlementRepository repository = new InMemoryEntitlementRepository();
    private final EntitlementService entitlements = new EntitlementService(
            repository, new InMemoryLessonPassRepository(), Clock.fixed(Instant.parse("2026-03-01T10:00:00Z"), ZoneOffset.UTC));
    private final UserId student = UserId.generate();

    /** FR-048, SRS 17.2: premium guides cannot be accessed without a valid entitlement. */
    @Test
    void thereIsNoAccessWithoutAnEntitlement() {
        assertFalse(entitlements.hasAccess(student, GUIDE));
    }

    @Test
    void aGrantGivesThatUserAccessToThatResourceOnly() {
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");

        assertTrue(entitlements.hasAccess(student, GUIDE));
        assertFalse(entitlements.hasAccess(student, OTHER_GUIDE));
        assertFalse(entitlements.hasAccess(UserId.generate(), GUIDE));
    }

    /** FR-070: prevent duplicate entitlement grants for the same transaction. */
    @Test
    void grantingTwiceForTheSamePurchaseCreatesOnlyOneEntitlement() {
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");

        assertEquals(1, repository.findByUser(student).size());
    }

    /** FR-046: purchased guides are placed in the student's library. */
    @Test
    void listsTheResourcesAUserIsEntitledTo() {
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");
        entitlements.grantForPurchase(student, OTHER_GUIDE, "purchase-2");

        assertEquals(2, entitlements.resourcesOf(student).size());
        assertTrue(entitlements.resourcesOf(student).containsAll(List.of(GUIDE, OTHER_GUIDE)));
    }

    /** FR-072 + assumption A-20: a refunded purchase no longer gives access. */
    @Test
    void revokingThePurchaseRemovesTheAccessItGave() {
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");

        entitlements.revokeForPurchase("purchase-1");

        assertFalse(entitlements.hasAccess(student, GUIDE));
        assertTrue(entitlements.resourcesOf(student).isEmpty());
    }

    @Test
    void revokingAPurchaseThatGrantedNothingIsReported() {
        assertThrows(NotFoundException.class, () -> entitlements.revokeForPurchase("unknown"));
    }

    /** Used to tell owners about changes to a purchased resource (SRS 6.9). */
    @Test
    void holdersOfAResourceAreTheUsersWithActiveAccess() {
        UserId other = UserId.generate();
        entitlements.grantForPurchase(student, GUIDE, "purchase-1");
        entitlements.grantForPurchase(other, GUIDE, "purchase-2");
        entitlements.revokeForPurchase("purchase-2");

        assertEquals(List.of(student), entitlements.holdersOf(GUIDE));
    }
}
