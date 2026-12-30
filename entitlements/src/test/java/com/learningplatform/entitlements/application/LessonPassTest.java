package com.learningplatform.entitlements.application;

import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A-52: a lesson pass opens every premium lesson, in every class, for the days it was bought for. */
class LessonPassTest {

    private static final Instant NOW = Instant.parse("2027-01-04T09:00:00Z");
    private static final Duration DAY = Duration.ofDays(1);
    private static final Duration WEEK = Duration.ofDays(7);
    private static final ResourceRef LESSON = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());
    private static final ResourceRef OTHER_LESSON = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());
    private static final ResourceRef GUIDE = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());

    private final MutableClock clock = new MutableClock(NOW);
    private final InMemoryLessonPassRepository passes = new InMemoryLessonPassRepository();
    private final EntitlementService entitlements =
            new EntitlementService(new InMemoryEntitlementRepository(), passes, clock);
    private final UserId student = UserId.generate();

    @Test
    void aPassOpensEveryPremiumLessonUntilItEnds() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        assertTrue(entitlements.canOpen(student, LESSON));
        assertTrue(entitlements.canOpen(student, OTHER_LESSON));
        assertEquals(Optional.of(NOW.plus(WEEK)), entitlements.lessonPassEnds(student));

        clock.advance(WEEK.minusSeconds(1));
        assertTrue(entitlements.canOpen(student, LESSON));
        clock.advance(Duration.ofSeconds(1));
        assertFalse(entitlements.canOpen(student, LESSON));
        assertEquals(Optional.empty(), entitlements.lessonPassEnds(student));
    }

    @Test
    void aPassOpensLessonsOnlyAndDoesNotMakeThemTheStudentsOwn() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        assertFalse(entitlements.canOpen(student, GUIDE), "guides are bought one at a time");
        assertFalse(entitlements.hasAccess(student, LESSON), "an archived lesson stays with those who bought it (A-18)");
        assertTrue(entitlements.resourcesOf(student).isEmpty(), "the library lists what was bought");
    }

    @Test
    void aPassIsOnlyForTheStudentWhoBoughtIt() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        assertFalse(entitlements.canOpen(UserId.generate(), LESSON));
    }

    @Test
    void aPassBoughtWhileAnotherRunsStartsWhenThatOneEnds() {
        entitlements.grantLessonPass(student, DAY, "purchase-1");
        clock.advance(Duration.ofHours(5));
        entitlements.grantLessonPass(student, WEEK, "purchase-2");

        assertEquals(Optional.of(NOW.plus(DAY).plus(WEEK)), entitlements.lessonPassEnds(student));
        clock.advance(DAY);
        assertTrue(entitlements.canOpen(student, LESSON), "no day of either pass is lost");
    }

    @Test
    void aPassBoughtAfterTheLastOneEndedStartsWhenItIsBought() {
        entitlements.grantLessonPass(student, DAY, "purchase-1");
        clock.advance(Duration.ofDays(3));
        entitlements.grantLessonPass(student, DAY, "purchase-2");

        assertEquals(Optional.of(NOW.plus(Duration.ofDays(4))), entitlements.lessonPassEnds(student));
    }

    /** FR-070: one payment grants once, however often it is confirmed. */
    @Test
    void grantingTwiceForOnePurchaseAddsOnePass() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        assertEquals(Optional.of(NOW.plus(WEEK)), entitlements.lessonPassEnds(student));
    }

    /** FR-072, A-20: a refund takes back what its purchase gave. */
    @Test
    void aRefundEndsThePassItPaidFor() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        entitlements.revokeForPurchase("purchase-1");

        assertFalse(entitlements.canOpen(student, LESSON));
        assertEquals(Optional.empty(), entitlements.lessonPassEnds(student));
    }

    @Test
    void aLessonBoughtBeforePassesStaysOpenWithoutOne() {
        entitlements.grantForPurchase(student, LESSON, "purchase-1");

        assertTrue(entitlements.canOpen(student, LESSON));
        assertFalse(entitlements.canOpen(student, OTHER_LESSON));
    }

    /** A-50: an erased account leaves no pass behind. */
    @Test
    void forgettingAStudentRemovesTheirPasses() {
        entitlements.grantLessonPass(student, WEEK, "purchase-1");

        entitlements.forget(student);

        assertTrue(passes.findByUser(student).isEmpty());
    }
}
