package com.learningplatform.entitlements.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntitlementTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final ResourceRef GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    @Test
    void aNewEntitlementIsActive() {
        assertTrue(new Entitlement(UserId.generate(), GUIDE, "purchase-1", NOW).isActive());
    }

    /** FR-072 + assumption A-20: a refund takes away the access the purchase gave. */
    @Test
    void aRevokedEntitlementIsNoLongerActive() {
        Entitlement entitlement = new Entitlement(UserId.generate(), GUIDE, "purchase-1", NOW);

        entitlement.revoke(NOW.plusSeconds(60));

        assertFalse(entitlement.isActive());
    }

    @Test
    void anEntitlementNeedsAUserAResourceAndTheGrantThatCreatedIt() {
        assertThrows(NullPointerException.class, () -> new Entitlement(null, GUIDE, "purchase-1", NOW));
        assertThrows(NullPointerException.class, () -> new Entitlement(UserId.generate(), null, "purchase-1", NOW));
        assertThrows(IllegalArgumentException.class, () -> new Entitlement(UserId.generate(), GUIDE, " ", NOW));
    }
}
