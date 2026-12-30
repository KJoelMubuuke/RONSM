package com.learningplatform.content.domain;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static com.learningplatform.content.domain.TestData.NOW;
import static com.learningplatform.content.domain.TestData.UGX_1000;
import static com.learningplatform.content.domain.TestData.details;
import static com.learningplatform.content.domain.TestData.lesson;
import static com.learningplatform.content.domain.TestData.material;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules every resource type shares, beyond the status transitions tested in LessonTest. */
class PublicationRulesTest {

    private static Lesson approved(Lesson resource) {
        resource.submitForReview();
        resource.approve();
        return resource;
    }

    /** SRS 16.1, FR-038: distribution rights must be verified before a resource is offered. */
    @Test
    void publishingRequiresConfirmedDistributionRights() {
        Lesson resource = approved(lesson("Ohm's law", AccessLevel.FREE));

        assertThrows(IllegalStateException.class, () -> resource.publish(NOW));
        assertEquals(PublicationStatus.APPROVED, resource.status());
    }

    /** FR-042, FR-064: the price is shown before purchase, so a premium resource sold on its own needs one. */
    @Test
    void aPremiumResourceCannotBePublishedWithoutAPrice() {
        AcademicMaterial resource = material("Circuits notes", AccessLevel.PREMIUM);
        resource.confirmDistributionRights(NOW);
        resource.submitForReview();
        resource.approve();

        assertThrows(IllegalStateException.class, () -> resource.publish(NOW));

        resource.setPrice(UGX_1000, NOW);
        resource.publish(NOW);
        assertEquals(PublicationStatus.PUBLISHED, resource.status());
    }

    /** A-52: a premium lesson is opened with a lesson pass, so it is published without a price and never priced. */
    @Test
    void aPremiumLessonHasNoPriceOfItsOwn() {
        Lesson resource = lesson("Circuits masterclass", AccessLevel.PREMIUM);
        resource.confirmDistributionRights(NOW);
        approved(resource);

        resource.publish(NOW);

        assertEquals(PublicationStatus.PUBLISHED, resource.status());
        assertThrows(IllegalStateException.class, () -> resource.setPrice(UGX_1000, NOW));
        assertTrue(resource.price().isEmpty());
    }

    /** A-52: a free lesson is made premium without a price; any other resource needs one (FR-049). */
    @Test
    void aLessonIsMadePremiumWithoutAPrice() {
        Lesson lesson = lesson("Circuits masterclass", AccessLevel.FREE);
        AcademicMaterial notes = material("Circuits notes", AccessLevel.FREE);

        lesson.makePremium(null, NOW);

        assertEquals(AccessLevel.PREMIUM, lesson.accessLevel());
        assertThrows(IllegalStateException.class, () -> lesson("Ohm's law", AccessLevel.FREE).makePremium(UGX_1000, NOW));
        assertThrows(IllegalArgumentException.class, () -> notes.makePremium(null, NOW));
    }

    /** FR-029: publication and update dates are displayed. */
    @Test
    void publishingRecordsThePublicationDate() {
        Lesson resource = lesson("Ohm's law", AccessLevel.FREE);
        resource.confirmDistributionRights(NOW);
        approved(resource);
        Instant publishedAt = NOW.plusSeconds(3600);

        resource.publish(publishedAt);

        assertEquals(publishedAt, resource.publishedAt().orElseThrow());
    }

    /** FR-029. */
    @Test
    void editingRecordsTheUpdateDate() {
        Lesson resource = lesson("Ohm's law", AccessLevel.FREE);
        Instant later = NOW.plusSeconds(60);

        resource.updateDetails(details("Ohm's law explained"), later);

        assertEquals("Ohm's law explained", resource.details().title());
        assertEquals(later, resource.updatedAt());
    }

    @Test
    void aPriceMustBeAboveZero() {
        AcademicMaterial resource = material("Circuits notes", AccessLevel.FREE);

        assertThrows(IllegalArgumentException.class, () -> resource.makePremium(Money.of(0, "UGX"), NOW));
        assertEquals(AccessLevel.FREE, resource.accessLevel());
    }

    /** FR-020, FR-028: free and premium are distinct; free resources carry no price. */
    @Test
    void onlyPremiumResourcesHaveAPrice() {
        AcademicMaterial resource = material("Ohm's law notes", AccessLevel.FREE);

        assertThrows(IllegalStateException.class, () -> resource.setPrice(UGX_1000, NOW));
    }

    @Test
    void makingAResourceFreeRemovesItsPrice() {
        AcademicMaterial resource = material("Circuits notes", AccessLevel.FREE);
        resource.makePremium(UGX_1000, NOW);

        resource.makeFree(NOW);

        assertEquals(AccessLevel.FREE, resource.accessLevel());
        assertTrue(resource.price().isEmpty());
    }

    /** Assumption A-17: archived resources are read-only. */
    @Test
    void archivedResourcesCannotBeEdited() {
        Lesson resource = lesson("Ohm's law", AccessLevel.FREE);
        resource.confirmDistributionRights(NOW);
        approved(resource).publish(NOW);
        resource.archive(NOW);

        assertThrows(IllegalStateException.class, () -> resource.updateDetails(details("New title"), NOW));
    }
}
