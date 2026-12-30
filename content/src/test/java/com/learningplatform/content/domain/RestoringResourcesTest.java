package com.learningplatform.content.domain;

import com.learningplatform.content.api.DocumentFile;

import com.learningplatform.content.api.AcademicMaterialId;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.LessonId;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.PremiumGuideId;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.content.domain.paper.QuestionPaper;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Optional;

import static com.learningplatform.content.domain.TestData.CREATOR;
import static com.learningplatform.content.domain.TestData.NOW;
import static com.learningplatform.content.domain.TestData.UGX_1000;
import static com.learningplatform.content.domain.TestData.details;
import static com.learningplatform.content.domain.TestData.detailsWithoutTopic;
import static com.learningplatform.content.domain.TestData.pdf;
import static com.learningplatform.content.domain.TestData.video;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS 7.3, 9.3: resources read back from storage keep where they are in the publication workflow
 * (SRS 6.10), and the rules keep applying to them.
 */
class RestoringResourcesTest {

    private static final Instant LATER = NOW.plusSeconds(3600);
    private static final ResourceState DRAFT = new ResourceState(Optional.empty(), PublicationStatus.DRAFT, false, false, NOW, Optional.empty());

    private static ResourceState published(Optional<Money> price) {
        return new ResourceState(price, PublicationStatus.PUBLISHED, true, true, LATER, Optional.of(LATER));
    }

    /** A-52: a premium lesson is opened with a lesson pass, so it comes back without a price. */
    @Test
    void aPublishedPremiumLessonComesBackPublished() {
        LessonId id = LessonId.generate();

        Lesson lesson = Lesson.restore(id, details("Ohm's law"), AccessLevel.PREMIUM, video(Duration.ofMinutes(12)), CREATOR, NOW,
                published(Optional.empty()));

        assertEquals(id, lesson.id());
        assertEquals(AccessLevel.PREMIUM, lesson.accessLevel());
        assertEquals(Optional.empty(), lesson.price());
        assertEquals(PublicationStatus.PUBLISHED, lesson.status());
        assertTrue(lesson.distributionRightsConfirmed());
        assertTrue(lesson.featured());
        assertEquals(NOW, lesson.createdAt());
        assertEquals(LATER, lesson.updatedAt());
        assertEquals(Optional.of(LATER), lesson.publishedAt());
    }

    @Test
    void theOtherResourceTypesComeBackToo() {
        DocumentFile preview = pdf();
        QuestionPaperId paperId = QuestionPaperId.generate();

        AcademicMaterial notes = AcademicMaterial.restore(AcademicMaterialId.generate(), detailsWithoutTopic("Notes"),
                AccessLevel.FREE, MaterialType.NOTES, pdf(), CREATOR, NOW, DRAFT);
        QuestionPaper paper = QuestionPaper.restore(paperId, detailsWithoutTopic("2024 Physics P1"),
                ExaminationType.PAST_PAPER, Year.of(2024), pdf(), CREATOR, NOW, published(Optional.empty()));
        PremiumGuide guide = PremiumGuide.restore(PremiumGuideId.generate(), detailsWithoutTopic("2024 P1 solutions"),
                paperId, pdf(), preview, CREATOR, NOW, DRAFT);

        assertEquals(MaterialType.NOTES, notes.materialType());
        assertEquals(PublicationStatus.DRAFT, notes.status());
        assertEquals(Optional.of(Year.of(2024)), paper.year());
        assertEquals(PublicationStatus.PUBLISHED, paper.status());
        assertEquals(Optional.of(paperId), guide.questionPaper());
        assertEquals(Optional.of(preview), guide.preview());
        assertEquals(AccessLevel.PREMIUM, guide.accessLevel());
    }

    @Test
    void theRulesStillApplyToARestoredResource() {
        Lesson lesson = Lesson.restore(LessonId.generate(), details("Ohm's law"), AccessLevel.FREE, video(Duration.ofMinutes(12)),
                CREATOR, NOW, published(Optional.empty()));

        assertThrows(IllegalStateException.class, () -> lesson.publish(LATER));
        lesson.archive(LATER);
        assertEquals(PublicationStatus.ARCHIVED, lesson.status());
        assertThrows(IllegalStateException.class, () -> lesson.updateDetails(details("New title"), LATER));
    }

    /** A stored resource can never come back in a state the workflow could not have reached. */
    @Test
    void impossibleStoredStatesAreRefused() {
        // FR-042: only premium resources have a price, and it is above zero.
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.FREE,
                new ResourceState(Optional.of(UGX_1000), PublicationStatus.DRAFT, false, false, NOW, Optional.empty())));
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.PREMIUM,
                new ResourceState(Optional.of(Money.of(0, "UGX")), PublicationStatus.DRAFT, false, false, NOW, Optional.empty())));
        // FR-019: a publication date exactly when published (or archived after publishing).
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.FREE,
                new ResourceState(Optional.empty(), PublicationStatus.PUBLISHED, true, false, NOW, Optional.empty())));
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.FREE,
                new ResourceState(Optional.empty(), PublicationStatus.DRAFT, false, false, NOW, Optional.of(NOW))));
        // SRS 16.1, FR-038: nothing is published without confirmed rights.
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.FREE,
                new ResourceState(Optional.empty(), PublicationStatus.ARCHIVED, false, false, NOW, Optional.of(NOW))));
        // FR-042: a published premium resource sold on its own has a price; A-52: a lesson never has one.
        assertThrows(IllegalArgumentException.class, () -> AcademicMaterial.restore(AcademicMaterialId.generate(),
                details("Notes"), AccessLevel.PREMIUM, MaterialType.NOTES, pdf(), CREATOR, NOW, published(Optional.empty())));
        assertThrows(IllegalArgumentException.class, () -> restoreLesson(AccessLevel.PREMIUM, published(Optional.of(UGX_1000))));
    }

    private static Lesson restoreLesson(AccessLevel accessLevel, ResourceState state) {
        return Lesson.restore(LessonId.generate(), details("Ohm's law"), accessLevel, video(Duration.ofMinutes(12)), CREATOR, NOW, state);
    }
}
