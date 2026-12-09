package com.learningplatform.bootstrap.storage;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.domain.Classification;
import com.learningplatform.content.domain.ContentOrigin;
import com.learningplatform.content.domain.ContentSource;
import com.learningplatform.content.domain.DocumentFile;
import com.learningplatform.content.domain.DocumentFormat;
import com.learningplatform.content.domain.Resource;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.content.domain.guide.PremiumGuide;
import com.learningplatform.content.domain.guide.PremiumGuideId;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.lesson.LessonId;
import com.learningplatform.content.domain.lesson.LessonMedia;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.content.domain.material.AcademicMaterialId;
import com.learningplatform.content.domain.paper.QuestionPaper;
import com.learningplatform.content.domain.paper.QuestionPaperId;
import com.learningplatform.content.infrastructure.JdbcResourceRepository;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The four resource types in PostgreSQL (SRS 6.2 to 6.5), with their place in the publication workflow
 * (SRS 6.10). Only metadata and storage keys are kept, never the files themselves (SRS 9.3).
 */
class PostgresContentStorageTest {

    private static final Instant NOW = Instant.parse("2026-04-01T08:00:00Z");
    private static final UserId CREATOR = UserId.generate();
    private static final EducationLevelId S4 = EducationLevelId.generate();
    private static final SubjectId PHYSICS = SubjectId.generate();
    private static final ContentSource ORIGINAL = new ContentSource(ContentOrigin.ORIGINAL, "Platform teaching team");

    private final JdbcResourceRepository resources = new JdbcResourceRepository(TestDatabase.jdbc());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    private static ResourceDetails details(String title) {
        return new ResourceDetails(title, "What a student will learn", Classification.of(S4, PHYSICS, TopicId.generate()), ORIGINAL);
    }

    private static ResourceDetails detailsWithoutTopic(String title) {
        return new ResourceDetails(title, "", Classification.of(S4, PHYSICS), new ContentSource(ContentOrigin.OFFICIAL_EXAMINATION, "UNEB"));
    }

    private static DocumentFile pdf(String key) {
        return new DocumentFile(new StorageReference(key), DocumentFormat.PDF, 250_000);
    }

    private static Lesson lesson() {
        return new Lesson(LessonId.generate(), details("Ohm's law"), AccessLevel.FREE,
                new LessonMedia(new StorageReference("videos/ohm"), Duration.ofMinutes(12).plusSeconds(30),
                        Optional.of(new StorageReference("transcripts/ohm.vtt"))),
                CREATOR, NOW);
    }

    private void assertComesBack(Resource resource) {
        assertThat(resources.find(resource.ref())).get().usingRecursiveComparison().isEqualTo(resource);
    }

    @Test
    void aLessonComesBackWithEveryField() {
        Lesson lesson = lesson();

        resources.save(lesson);

        assertComesBack(lesson);
    }

    @Test
    void aLessonWithoutATranscriptComesBack() {
        Lesson lesson = new Lesson(LessonId.generate(), details("Ohm's law"), AccessLevel.FREE,
                new LessonMedia(new StorageReference("videos/ohm"), Duration.ofMinutes(12), Optional.empty()), CREATOR, NOW);

        resources.save(lesson);

        assertComesBack(lesson);
    }

    @Test
    void anAcademicMaterialComesBackWithEveryField() {
        AcademicMaterial notes = new AcademicMaterial(AcademicMaterialId.generate(), detailsWithoutTopic("Electricity notes"),
                AccessLevel.PREMIUM, MaterialType.FORMULA_SHEET,
                new DocumentFile(new StorageReference("documents/formulae.png"), DocumentFormat.PNG, 81_920), CREATOR, NOW);
        notes.setPrice(Money.of(1500, "UGX"), NOW.plusSeconds(1));

        resources.save(notes);

        assertComesBack(notes);
    }

    @Test
    void questionPapersComeBackWithOrWithoutAYear() {
        QuestionPaper dated = new QuestionPaper(QuestionPaperId.generate(), detailsWithoutTopic("2024 Physics P1"),
                ExaminationType.PAST_PAPER, Year.of(2024), pdf("documents/2024-p1.pdf"), CREATOR, NOW);
        QuestionPaper practice = new QuestionPaper(QuestionPaperId.generate(), detailsWithoutTopic("Practice paper"),
                ExaminationType.PRACTICE_PAPER, null, pdf("documents/practice.pdf"), CREATOR, NOW);

        resources.save(dated);
        resources.save(practice);

        assertComesBack(dated);
        assertComesBack(practice);
    }

    @Test
    void guidesComeBackWithOrWithoutAPaperAndAPreview() {
        PremiumGuide paperGuide = new PremiumGuide(PremiumGuideId.generate(), detailsWithoutTopic("2024 P1 solutions"),
                QuestionPaperId.generate(), pdf("documents/solutions.pdf"),
                new DocumentFile(new StorageReference("documents/solutions-preview.jpg"), DocumentFormat.JPEG, 40_000), CREATOR, NOW);
        PremiumGuide topicGuide = new PremiumGuide(PremiumGuideId.generate(), details("Electricity revision guide"),
                null, pdf("documents/revision.pdf"), null, CREATOR, NOW);

        resources.save(paperGuide);
        resources.save(topicGuide);

        assertComesBack(paperGuide);
        assertComesBack(topicGuide);
    }

    /** SRS 6.10, 16.1, FR-019, FR-042, FR-049, FR-057. */
    @Test
    void theWorkflowStateIsKept() {
        Lesson lesson = lesson();
        resources.save(lesson);

        lesson.submitForReview();
        lesson.approve();
        lesson.confirmDistributionRights(NOW.plusSeconds(10));
        lesson.makePremium(Money.of(2000, "UGX"), NOW.plusSeconds(20));
        lesson.publish(NOW.plusSeconds(30));
        lesson.setFeatured(true);
        resources.save(lesson);

        assertComesBack(lesson);
        assertThat(resources.findAll()).hasSize(1);
    }

    @Test
    void anArchivedResourceStaysArchived() {
        QuestionPaper paper = new QuestionPaper(QuestionPaperId.generate(), detailsWithoutTopic("2024 Physics P1"),
                ExaminationType.PAST_PAPER, Year.of(2024), pdf("documents/2024-p1.pdf"), CREATOR, NOW);
        paper.submitForReview();
        paper.approve();
        paper.confirmDistributionRights(NOW);
        paper.publish(NOW.plusSeconds(10));
        paper.archive(NOW.plusSeconds(20));

        resources.save(paper);

        assertComesBack(paper);
    }

    @Test
    void editedDetailsAreKept() {
        AcademicMaterial notes = new AcademicMaterial(AcademicMaterialId.generate(), details("Electricity notes"),
                AccessLevel.FREE, MaterialType.NOTES, pdf("documents/notes.pdf"), CREATOR, NOW);
        resources.save(notes);

        notes.updateDetails(detailsWithoutTopic("Electricity: summary notes"), NOW.plusSeconds(60));
        resources.save(notes);

        assertComesBack(notes);
    }

    @Test
    void aResourceIsFoundByItsTypeAndId() {
        Lesson lesson = lesson();
        resources.save(lesson);

        assertThat(resources.find(new ResourceRef(ResourceType.PREMIUM_GUIDE, lesson.id().value()))).isEmpty();
        assertThat(resources.find(new ResourceRef(ResourceType.LESSON, LessonId.generate().value()))).isEmpty();
    }

    @Test
    void allResourcesAreListed() {
        Lesson lesson = lesson();
        AcademicMaterial notes = new AcademicMaterial(AcademicMaterialId.generate(), detailsWithoutTopic("Notes"),
                AccessLevel.FREE, MaterialType.NOTES, pdf("documents/notes.pdf"), CREATOR, NOW);
        QuestionPaper paper = new QuestionPaper(QuestionPaperId.generate(), detailsWithoutTopic("2024 Physics P1"),
                ExaminationType.PAST_PAPER, Year.of(2024), pdf("documents/2024-p1.pdf"), CREATOR, NOW);
        PremiumGuide guide = new PremiumGuide(PremiumGuideId.generate(), detailsWithoutTopic("2024 P1 solutions"),
                paper.id(), pdf("documents/solutions.pdf"), null, CREATOR, NOW);
        resources.save(lesson);
        resources.save(notes);
        resources.save(paper);
        resources.save(guide);

        assertThat(resources.findAll()).usingRecursiveFieldByFieldElementComparator()
                .containsExactlyInAnyOrder(lesson, notes, paper, guide);
    }
}
