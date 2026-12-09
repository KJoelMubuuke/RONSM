package com.learningplatform.entitlements.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void aRevokedEntitlementTellsWhenItWasRevoked() {
        Entitlement entitlement = new Entitlement(UserId.generate(), GUIDE, "purchase-1", NOW);
        assertEquals(Optional.empty(), entitlement.revokedAt());

        entitlement.revoke(NOW.plusSeconds(60));

        assertEquals(Optional.of(NOW.plusSeconds(60)), entitlement.revokedAt());
    }

    /** SRS 7.3: access is recovered after a restart, and a refund (FR-072) stays in force. */
    @Test
    void aStoredEntitlementCanBeRestoredWithItsRevocation() {
        UserId user = UserId.generate();

        Entitlement revoked = Entitlement.restore(user, GUIDE, "purchase-1", NOW, Optional.of(NOW.plusSeconds(60)));
        Entitlement active = Entitlement.restore(user, GUIDE, "purchase-2", NOW, Optional.empty());

        assertFalse(revoked.isActive());
        assertEquals(Optional.of(NOW.plusSeconds(60)), revoked.revokedAt());
        assertTrue(active.isActive());
        assertEquals("purchase-2", active.sourceReference());
    }
}
