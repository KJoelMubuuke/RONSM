package com.learningplatform.content.domain;

import com.learningplatform.content.api.Classification;
import com.learningplatform.content.api.ContentOrigin;
import com.learningplatform.content.api.ContentSource;
import com.learningplatform.content.api.DocumentFile;
import com.learningplatform.content.api.DocumentFormat;
import com.learningplatform.content.api.ResourceDetails;
import com.learningplatform.content.api.StorageReference;

import com.learningplatform.content.api.AcademicMaterialId;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.MaterialType;
import com.learningplatform.content.api.LessonId;
import com.learningplatform.content.api.LessonMedia;
import com.learningplatform.content.domain.lesson.Lesson;
import com.learningplatform.content.domain.material.AcademicMaterial;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Ready-made valid values for domain tests, so each test only spells out what it is about. */
public final class TestData {

    public static final Instant NOW = Instant.parse("2026-04-01T08:00:00Z");
    public static final UserId CREATOR = UserId.generate();
    public static final EducationLevelId S4 = EducationLevelId.generate();
    public static final SubjectId PHYSICS = SubjectId.generate();
    public static final TopicId ELECTRICITY = TopicId.generate();
    public static final ContentSource ORIGINAL = new ContentSource(ContentOrigin.ORIGINAL, "Platform teaching team");
    public static final Money UGX_1000 = Money.of(1000, "UGX");

    private TestData() {
    }

    public static ResourceDetails details(String title) {
        return new ResourceDetails(title, "", Classification.of(S4, PHYSICS, ELECTRICITY), ORIGINAL);
    }

    public static ResourceDetails detailsWithoutTopic(String title) {
        return new ResourceDetails(title, "", Classification.of(S4, PHYSICS), ORIGINAL);
    }

    public static LessonMedia video(Duration duration) {
        return new LessonMedia(new StorageReference("videos/" + UUID.randomUUID()), duration, Optional.empty());
    }

    public static DocumentFile pdf() {
        return new DocumentFile(new StorageReference("documents/" + UUID.randomUUID()), DocumentFormat.PDF, 250_000);
    }

    public static AcademicMaterial material(String title, AccessLevel accessLevel) {
        return new AcademicMaterial(AcademicMaterialId.generate(), details(title), accessLevel, MaterialType.NOTES, pdf(),
                CREATOR, NOW);
    }

    public static Lesson lesson(String title, AccessLevel accessLevel) {
        return new Lesson(LessonId.generate(), details(title), accessLevel, video(Duration.ofMinutes(12)), CREATOR, NOW);
    }
}
