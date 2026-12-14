package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentOrigin;
import com.learningplatform.content.api.ManagedResource;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Test;
import java.time.Year;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicationServiceTest {

    private final ContentFixture fx = new ContentFixture();
    private final PublicationService publication = fx.publication;

    /** SRS 4.2: creators "submit content for review and publication". */
    @Test
    void aCreatorSubmitsTheirOwnDraftForReview() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);

        publication.submitForReview(fx.creator, lesson);

        assertEquals(PublicationStatus.SUBMITTED_FOR_REVIEW, fx.queries.find(lesson).orElseThrow().status());
    }

    @Test
    void aCreatorCannotSubmitSomeoneElsesDraft() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);

        assertThrows(AccessDeniedException.class, () -> publication.submitForReview(fx.otherCreator, lesson));
    }

    /** FR-019: administrator approval before publication. SRS 4.3: administrators approve and publish. */
    @Test
    void onlyAdministratorsApproveAndPublish() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);
        publication.submitForReview(fx.creator, lesson);

        assertThrows(AccessDeniedException.class, () -> publication.approve(fx.creator, lesson));
        publication.approve(fx.admin, lesson);
        publication.confirmDistributionRights(fx.admin, lesson);
        assertThrows(AccessDeniedException.class, () -> publication.publish(fx.creator, lesson));
        assertEquals(PublicationStatus.APPROVED, fx.queries.find(lesson).orElseThrow().status());
    }

    /** SRS 6.9: new lessons, materials, papers and guides are notified. */
    @Test
    void publishingMakesTheResourceVisibleAndIsAnnounced() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        assertEquals(List.of(lesson), fx.queries.search(ContentQuery.everything()).stream().map(ResourceSummary::ref).toList());
        ResourcePublished event = assertInstanceOf(ResourcePublished.class, fx.events.getLast());
        assertEquals(lesson, event.resource());
        assertEquals("Ohm's law", event.title());
    }

    /** SRS 7.3, 17.2: sensitive administrative operations are logged. */
    @Test
    void reviewAndPublicationStepsAreAudited() {
        fx.publishedFreeLesson("Ohm's law");

        assertEquals(List.of("SUBMIT_FOR_REVIEW", "APPROVE", "CONFIRM_RIGHTS", "PUBLISH"),
                fx.audit.stream().map(AuditEntry::action).toList());
    }

    @Test
    void requestedChangesSendTheResourceBackToItsCreator() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);
        publication.submitForReview(fx.creator, lesson);

        publication.requestChanges(fx.admin, lesson);
        fx.authoring.updateDetails(fx.creator, lesson, fx.physicsLessonDetails("Ohm's law, fixed"));

        assertEquals(PublicationStatus.DRAFT, fx.queries.find(lesson).orElseThrow().status());
    }

    /** SRS 4.3 archive; 6.9 "changes to purchased-resource availability" are notified. */
    @Test
    void archivingHidesTheResourceAndIsAnnounced() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        publication.archive(fx.admin, lesson);

        assertTrue(fx.queries.search(ContentQuery.everything()).isEmpty());
        assertEquals(lesson, assertInstanceOf(ResourceArchived.class, fx.events.getLast()).resource());
    }

    /** FR-049, SRS 4.3, 6.10: only administrators set prices or change premium content. */
    @Test
    void onlyAdministratorsSetPrices() {
        ResourceRef lesson = fx.draftLesson("Circuits masterclass", AccessLevel.PREMIUM);

        assertThrows(AccessDeniedException.class, () -> publication.setPrice(fx.creator, lesson, Money.of(1500, "UGX")));
        publication.setPrice(fx.admin, lesson, Money.of(1500, "UGX"));

        assertEquals(Money.of(1500, "UGX"), fx.queries.find(lesson).orElseThrow().price().orElseThrow());
    }

    /** SRS 14.1: the dashboard's content approval queue. */
    @Test
    void theReviewQueueListsSubmittedResources() {
        ResourceRef submitted = fx.draftLesson("Ohm's law", AccessLevel.FREE);
        fx.draftLesson("Still a draft", AccessLevel.FREE);
        publication.submitForReview(fx.creator, submitted);

        assertEquals(List.of(submitted), publication.reviewQueue(fx.admin).stream().map(ResourceSummary::ref).toList());
        assertThrows(AccessDeniedException.class, () -> publication.reviewQueue(fx.creator));
    }

    @Test
    void unknownResourcesAreReported() {
        assertThrows(NotFoundException.class,
                () -> publication.approve(fx.admin, new ResourceRef(ResourceType.LESSON, UUID.randomUUID())));
    }

    /** SRS 6.10, 14.1: each section of the dashboard lists its resources in every status, most recently changed first. */
    @Test
    void administratorsListEveryResourceOfATypeInAnyStatus() {
        ResourceRef draft = fx.draftLesson("Still a draft", AccessLevel.FREE);
        fx.clock.advance(Duration.ofMinutes(1));
        ResourceRef submitted = fx.draftLesson("Waiting for review", AccessLevel.FREE);
        publication.submitForReview(fx.creator, submitted);
        ResourceRef published = fx.publishedFreeLesson("Already out");
        fx.publishedMaterial("Not a lesson", MaterialType.NOTES, AccessLevel.FREE);

        assertEquals(List.of(published, submitted, draft),
                refs(publication.managed(fx.admin, Optional.of(ResourceType.LESSON), Optional.empty())));
        assertEquals(4, publication.managed(fx.admin, Optional.empty(), Optional.empty()).size());
    }

    /** SRS 6.10: published and archived content are managed apart. */
    @Test
    void administratorsListTheResourcesInOneStatus() {
        ResourceRef archived = fx.publishedFreeLesson("Old lesson");
        publication.archive(fx.admin, archived);
        fx.publishedFreeLesson("Current lesson");

        assertEquals(List.of(archived),
                refs(publication.managed(fx.admin, Optional.empty(), Optional.of(PublicationStatus.ARCHIVED))));
    }

    /** SRS 16.1, FR-038: the review shows where a resource comes from and whether it may be distributed. */
    @Test
    void aManagedResourceShowsItsOriginAndWhetherItsRightsAreConfirmed() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);
        publication.submitForReview(fx.creator, lesson);

        ManagedResource before = publication.managed(fx.admin, lesson);
        publication.approve(fx.admin, lesson);
        publication.confirmDistributionRights(fx.admin, lesson);
        ManagedResource after = publication.managed(fx.admin, lesson);

        assertEquals(lesson, before.summary().ref());
        assertEquals(PublicationStatus.SUBMITTED_FOR_REVIEW, before.summary().status());
        assertEquals(ContentOrigin.OFFICIAL_EXAMINATION, before.origin());
        assertFalse(before.distributionRightsConfirmed());
        assertTrue(after.distributionRightsConfirmed());
    }

    /** SRS 4.3, 6.10: managing content is for administrators. */
    @Test
    void onlyAdministratorsSeeTheResourcesTheyManage() {
        ResourceRef lesson = fx.draftLesson("Mine", AccessLevel.FREE);

        assertThrows(AccessDeniedException.class, () -> publication.managed(fx.creator, Optional.empty(), Optional.empty()));
        assertThrows(AccessDeniedException.class, () -> publication.managed(fx.creator, lesson));
        assertThrows(NotFoundException.class,
                () -> publication.managed(fx.admin, new ResourceRef(ResourceType.LESSON, UUID.randomUUID())));
    }

    private static List<ResourceRef> refs(List<ManagedResource> managed) {
        return managed.stream().map(resource -> resource.summary().ref()).toList();
    }

    /** A-42: the owner's setting; premium guides go to review unless an administrator turns that off. */
    @Test
    void administratorsMayLetPremiumGuidesSkipReview() {
        assertTrue(publication.premiumGuideReviewRequired(fx.admin));
        assertThrows(AccessDeniedException.class, () -> publication.requirePremiumGuideReview(fx.creator, false));

        publication.requirePremiumGuideReview(fx.admin, false);
        assertFalse(publication.premiumGuideReviewRequired(fx.admin));
        assertTrue(fx.audit.stream().anyMatch(entry -> entry.action().equals("SET_PREMIUM_GUIDE_REVIEW") && entry.target().equals("off")));

        var paper = fx.publishedPaper("Maths P1", fx.s6, fx.mathematics, Year.of(2024));
        ResourceRef guide = fx.authoring.createPremiumGuide(fx.creator,
                new NewPremiumGuide(fx.details("Maths P1 guide", fx.s6, fx.mathematics, null), paper, fx.pdf(), fx.pdf())).toRef();
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);
        publication.submitForReview(fx.creator, guide);
        publication.submitForReview(fx.creator, lesson);

        assertEquals(PublicationStatus.APPROVED, fx.queries.find(guide).orElseThrow().status());
        assertEquals(PublicationStatus.SUBMITTED_FOR_REVIEW, fx.queries.find(lesson).orElseThrow().status());
    }
}
