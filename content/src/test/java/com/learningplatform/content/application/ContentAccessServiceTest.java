package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.api.ResourceAccessed;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Year;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 9.3: "The backend should verify entitlement before issuing access to premium resources." */
class ContentAccessServiceTest {

    private static final Money PRICE = Money.of(1000, "UGX");

    private final ContentFixture fx = new ContentFixture();
    private final ContentAccessService access = fx.access;

    @Test
    void aStudentOpensAPublishedFreeResource() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        ContentDelivery delivery = access.open(fx.student, lesson);

        assertEquals(lesson, delivery.resource());
        assertFalse(delivery.downloadAllowed());
    }

    @Test
    void unpublishedResourcesAreInvisibleToStudents() {
        ResourceRef draft = fx.draftLesson("Work in progress", AccessLevel.FREE);

        assertThrows(NotFoundException.class, () -> access.open(fx.student, draft));
    }

    /** FR-048, SRS 7.3, 17.2: premium content cannot be opened without a valid entitlement. */
    @Test
    void premiumContentNeedsAnEntitlement() {
        ResourceRef lesson = fx.publishedPremiumLesson("Circuits masterclass");

        assertThrows(AccessDeniedException.class, () -> access.open(fx.student, lesson));
    }

    @Test
    void anEntitledStudentOpensPremiumContent() {
        ResourceRef lesson = fx.publishedPremiumLesson("Circuits masterclass");
        fx.entitle(fx.student, lesson);

        assertEquals(lesson, access.open(fx.student, lesson).resource());
    }

    /** A-52: a running lesson pass opens every premium lesson, but nothing else that is sold. */
    @Test
    void aLessonPassOpensEveryPremiumLessonButNoGuide() {
        ResourceRef lesson = fx.publishedPremiumLesson("Circuits masterclass");
        ResourceRef transcribed = fx.publishedLessonWithTranscript("Vectors", AccessLevel.PREMIUM);
        ResourceRef guide = fx.publishedGuide("Solutions", null, PRICE);
        fx.givePass(fx.student);

        assertEquals(lesson, access.open(fx.student, lesson).resource());
        assertTrue(access.transcript(fx.student, transcribed).isPresent());
        assertThrows(AccessDeniedException.class, () -> access.open(fx.student, guide));
    }

    /** FR-017: a lesson's transcript is given wherever the lesson itself may be opened. */
    @Test
    void aLessonsTranscriptIsGivenToWhoeverMayOpenIt() {
        ResourceRef lesson = fx.publishedLessonWithTranscript("Ohm's law", AccessLevel.FREE);

        assertTrue(access.transcript(fx.student, lesson).orElseThrow().key().endsWith(".vtt"));
    }

    /** FR-017, FR-048: a premium lesson's transcript needs the purchase, as the lesson does. */
    @Test
    void aPremiumLessonsTranscriptNeedsAnEntitlement() {
        ResourceRef lesson = fx.publishedLessonWithTranscript("Circuits masterclass", AccessLevel.PREMIUM);

        assertThrows(AccessDeniedException.class, () -> access.transcript(fx.student, lesson));
        fx.entitle(fx.student, lesson);
        assertTrue(access.transcript(fx.student, lesson).isPresent());
    }

    @Test
    void aLessonWithoutATranscriptHasNone() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        assertTrue(access.transcript(fx.student, lesson).isEmpty());
    }

    /** FR-047 + assumption A-18: previously purchased resources stay available after they are archived. */
    @Test
    void purchasedContentStaysAvailableAfterArchiving() {
        ResourceRef guide = fx.publishedGuide("Solutions", null, PRICE);
        fx.entitle(fx.student, guide);

        fx.publication.archive(fx.admin, guide);

        assertEquals(guide, access.open(fx.student, guide).resource());
    }

    @Test
    void archivedFreeContentIsNoLongerOffered() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");
        fx.publication.archive(fx.admin, lesson);

        assertThrows(NotFoundException.class, () -> access.open(fx.student, lesson));
    }

    /** SRS 14.2 step 33: "Preview the resource" before it is published. */
    @Test
    void administratorsPreviewUnpublishedContent() {
        ResourceRef draft = fx.draftLesson("Work in progress", AccessLevel.PREMIUM);

        assertEquals(draft, access.open(fx.admin, draft).resource());
    }

    @Test
    void creatorsOpenTheirOwnDraftsButNotOthers() {
        ResourceRef draft = fx.draftLesson("Work in progress", AccessLevel.FREE);

        assertEquals(draft, access.open(fx.creator, draft).resource());
        assertThrows(NotFoundException.class, () -> access.open(fx.otherCreator, draft));
    }

    /** SRS 13.2: lessons are streamed in the first release. */
    @Test
    void lessonsCannotBeDownloaded() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        assertThrows(AccessDeniedException.class, () -> access.download(fx.student, lesson));
    }

    /** FR-035, SRS 13.1: free question papers can be downloaded for offline use. */
    @Test
    void freeQuestionPapersCanBeDownloaded() {
        QuestionPaperId paper = fx.publishedPaper("Physics 2023 Paper 1", fx.s4, fx.physics, Year.of(2023));

        ContentDelivery delivery = access.download(fx.student, paper.toRef());

        assertTrue(delivery.downloadAllowed());
    }

    /** FR-059, FR-060: what a student opens becomes their learning history. */
    @Test
    void openingByAStudentIsAnnounced() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");

        access.open(fx.student, lesson);

        ResourceAccessed event = assertInstanceOf(ResourceAccessed.class, fx.events.getLast());
        assertEquals(fx.student.userId(), event.user());
        assertEquals(lesson, event.resource());
    }

    /** FR-043, SRS 11.1: "Samples of premium guides" are free. */
    @Test
    void aGuidePreviewNeedsNoPurchase() {
        ResourceRef guide = fx.publishedGuide("Solutions", null, PRICE);

        assertTrue(access.preview(guide).isPresent());
    }

    /** FR-012, FR-042, FR-064: a published resource is described before it is bought, so its price can be shown. */
    @Test
    void anyoneSignedInSeesThePriceOfAPublishedPremiumResourceBeforeBuyingIt() {
        ResourceRef guide = fx.publishedGuide("Circuits solutions", null, PRICE);

        ResourceSummary details = access.describe(fx.student, guide);

        assertEquals("Circuits solutions", details.title());
        assertEquals(Optional.of(PRICE), details.price());
    }

    /** The same rule as opening: unpublished work is invisible, so students cannot even learn that it exists. */
    @Test
    void unpublishedWorkIsDescribedOnlyToItsCreatorAndAdministrators() {
        ResourceRef draft = fx.draftLesson("Work in progress", AccessLevel.FREE);

        assertThrows(NotFoundException.class, () -> access.describe(fx.student, draft));
        assertThrows(NotFoundException.class, () -> access.describe(fx.otherCreator, draft));
        assertEquals(draft, access.describe(fx.creator, draft).ref());
        assertEquals(draft, access.describe(fx.admin, draft).ref());
    }

    /** FR-047, assumption A-18: an archived resource stays visible to those who bought it, and only to them. */
    @Test
    void anArchivedResourceIsDescribedOnlyToThoseWhoBoughtIt() {
        ResourceRef guide = fx.publishedGuide("Solutions", null, PRICE);
        fx.entitle(fx.student, guide);
        fx.publication.archive(fx.admin, guide);
        Actor otherStudent = new Actor(UserId.generate(), Role.STUDENT);

        assertEquals(guide, access.describe(fx.student, guide).ref());
        assertThrows(NotFoundException.class, () -> access.describe(otherStudent, guide));
    }

    /** FR-059: the learning history records what a student opens, not what they look at in a list. */
    @Test
    void lookingAtTheDetailsIsNotRecordedAsOpening() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohm's law");
        int eventsBefore = fx.events.size();

        access.describe(fx.student, lesson);

        assertEquals(eventsBefore, fx.events.size());
    }

    @Test
    void anUnknownResourceIsNotFound() {
        ResourceRef unknown = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());

        assertThrows(NotFoundException.class, () -> access.describe(fx.admin, unknown));
    }
}
