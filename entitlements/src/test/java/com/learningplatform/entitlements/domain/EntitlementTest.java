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
}
