package com.learningplatform.content.application;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.content.domain.paper.QuestionPaperId;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.curriculum.api.SubjectId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContentAuthoringServiceTest {

    private final ContentFixture fx = new ContentFixture();

    /** FR-018: "authorised creators" upload lessons; students do not. */
    @Test
    void studentsCannotUploadContent() {
        assertThrows(AccessDeniedException.class, () -> fx.authoring.createLesson(fx.student,
                new NewLesson(fx.physicsLessonDetails("Ohm's law"), AccessLevel.FREE, ContentFixture.video(10))));
    }

    /** FR-018, SRS 14.2: an upload starts as the creator's draft. */
    @Test
    void anUploadStartsAsTheCreatorsDraft() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);

        ResourceSummary summary = fx.queries.find(lesson).orElseThrow();
        assertEquals(PublicationStatus.DRAFT, summary.status());
        assertEquals(List.of(lesson), fx.queries.authoredBy(fx.creator).stream().map(ResourceSummary::ref).toList());
    }

    /** SRS 14.2 step 29: subject, level and topic are chosen from the curriculum. */
    @Test
    void theClassificationMustUseAnExistingLevelAndSubject() {
        assertThrows(NotFoundException.class, () -> fx.authoring.createLesson(fx.creator, new NewLesson(
                fx.details("Ohm's law", fx.s4, SubjectId.generate(), fx.electricity), AccessLevel.FREE, ContentFixture.video(10))));
    }

    @Test
    void theTopicMustBelongToTheChosenSubject() {
        assertThrows(IllegalArgumentException.class, () -> fx.authoring.createLesson(fx.creator, new NewLesson(
                fx.details("Ohm's law", fx.s4, fx.physics, fx.probability), AccessLevel.FREE, ContentFixture.video(10))));
    }

    /** SRS 4.2: creators work on their own resources; once submitted, a draft is in the reviewer's hands. */
    @Test
    void creatorsEditOnlyTheirOwnDrafts() {
        ResourceRef lesson = fx.draftLesson("Ohm's law", AccessLevel.FREE);

        assertThrows(AccessDeniedException.class,
                () -> fx.authoring.updateDetails(fx.otherCreator, lesson, fx.physicsLessonDetails("Mine now")));

        fx.authoring.updateDetails(fx.creator, lesson, fx.physicsLessonDetails("Ohm's law, revised"));
        fx.publication.submitForReview(fx.creator, lesson);

        assertThrows(AccessDeniedException.class,
                () -> fx.authoring.updateDetails(fx.creator, lesson, fx.physicsLessonDetails("Sneaky edit")));
        assertEquals("Ohm's law, revised", fx.queries.find(lesson).orElseThrow().title());
    }

    /** FR-051, SRS 4.3, 16.2: administrators correct published resources; corrections are audited. */
    @Test
    void administratorsCanCorrectAPublishedResource() {
        ResourceRef lesson = fx.publishedFreeLesson("Ohms law");

        fx.authoring.updateDetails(fx.admin, lesson, fx.physicsLessonDetails("Ohm's law"));

        assertEquals("Ohm's law", fx.queries.find(lesson).orElseThrow().title());
        assertEquals("CORRECT", fx.audit.getLast().action());
    }

    /** FR-039: a guide links to a question paper that exists. */
    @Test
    void aGuideCanOnlyBeLinkedToAnExistingQuestionPaper() {
        assertThrows(NotFoundException.class, () -> fx.authoring.createPremiumGuide(fx.creator, new NewPremiumGuide(
                fx.details("Solutions", fx.s6, fx.mathematics, null), QuestionPaperId.generate(), ContentFixture.pdf(), null)));
    }
}
