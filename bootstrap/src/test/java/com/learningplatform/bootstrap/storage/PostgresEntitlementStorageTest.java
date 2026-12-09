package com.learningplatform.bootstrap.storage;

import com.learningplatform.entitlements.domain.Entitlement;
import com.learningplatform.entitlements.infrastructure.JdbcEntitlementRepository;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Entitlements in PostgreSQL. This is what lets purchased access survive an application restart
 * (SRS 7.3) and a device change (SRS 8.4); a refund's revocation must survive too (FR-072).
 */
class PostgresEntitlementStorageTest {

    private static final Instant GRANTED = Instant.parse("2026-03-01T10:00:00Z");

    private final JdbcEntitlementRepository entitlements = new JdbcEntitlementRepository(TestDatabase.jdbc());
    private final UserId student = UserId.generate();
    private final ResourceRef guide = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    @Test
    void aSavedEntitlementComesBackWithEveryField() {
        Entitlement entitlement = new Entitlement(student, guide, "purchase-1", GRANTED);

        entitlements.save(entitlement);

        assertThat(entitlements.findBySource("purchase-1")).get().usingRecursiveComparison().isEqualTo(entitlement);
    }

    @Test
    void aRevocationIsKept() {
        Entitlement entitlement = new Entitlement(student, guide, "purchase-1", GRANTED);
        entitlements.save(entitlement);

        entitlement.revoke(GRANTED.plusSeconds(3600));
        entitlements.save(entitlement);

        assertThat(entitlements.findBySource("purchase-1")).get().usingRecursiveComparison().isEqualTo(entitlement);
        assertThat(entitlements.findBySource("purchase-1")).get().extracting(Entitlement::isActive).isEqualTo(false);
        assertThat(entitlements.findByUser(student)).hasSize(1);
    }

    @Test
    void entitlementsAreFoundByUser() {
        Entitlement first = new Entitlement(student, guide, "purchase-1", GRANTED);
        Entitlement second = new Entitlement(student, new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID()), "purchase-2", GRANTED);
        Entitlement someoneElses = new Entitlement(UserId.generate(), guide, "purchase-3", GRANTED);
        entitlements.save(first);
        entitlements.save(second);
        entitlements.save(someoneElses);

        assertThat(entitlements.findByUser(student))
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(first, second);
    }

    @Test
    void entitlementsAreFoundByResource() {
        Entitlement mine = new Entitlement(student, guide, "purchase-1", GRANTED);
        Entitlement theirs = new Entitlement(UserId.generate(), guide, "purchase-2", GRANTED);
        Entitlement otherGuide = new Entitlement(student, new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID()), "purchase-3", GRANTED);
        Entitlement sameIdOtherType = new Entitlement(student, new ResourceRef(ResourceType.LESSON, guide.id()), "purchase-4", GRANTED);
        entitlements.save(mine);
        entitlements.save(theirs);
        entitlements.save(otherGuide);
        entitlements.save(sameIdOtherType);

        assertThat(entitlements.findByResource(guide))
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(mine, theirs);
    }

    @Test
    void anUnknownSourceFindsNothing() {
        assertThat(entitlements.findBySource("no-such-purchase")).isEmpty();
    }
}
