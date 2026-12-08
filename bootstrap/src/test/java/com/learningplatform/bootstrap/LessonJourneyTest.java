package com.learningplatform.bootstrap;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentQuery;
import com.learningplatform.content.application.NewLesson;
import com.learningplatform.content.domain.Classification;
import com.learningplatform.content.domain.ContentOrigin;
import com.learningplatform.content.domain.ContentSource;
import com.learningplatform.content.domain.ResourceDetails;
import com.learningplatform.content.domain.StorageReference;
import com.learningplatform.content.domain.lesson.LessonMedia;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.learning.application.RecentItem;
import com.learningplatform.learning.application.UsageLine;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.learningplatform.bootstrap.TestPlatform.refs;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 14.2 (content upload process), 6.1 (lessons), 6.7 (progress) and 6.9 (new-content alert), end to end. */
class LessonJourneyTest {

    private final TestPlatform fx = new TestPlatform();
    private final Platform platform = fx.platform;

    @Test
    void aTeacherUploadsALessonThatStudentsLearnFrom() {
        Instant start = fx.clock.instant();
        SubjectId physics = fx.curriculum.subject("Physics");
        TopicId electricity = platform.curriculum().createTopic(fx.admin, physics, "Electricity");
        platform.notifications().setNewContentAlerts(fx.student, true);

        // Steps 27-31: type, title and description, classification, file, free access.
        ResourceRef lesson = platform.authoring().createLesson(fx.creator, new NewLesson(
                new ResourceDetails("Ohm's law", "Current, voltage and resistance",
                        Classification.of(fx.curriculum.level("S4"), physics, electricity),
                        new ContentSource(ContentOrigin.TEACHER_CREATED, "Mr Okello")),
                AccessLevel.FREE,
                new LessonMedia(new StorageReference("videos/ohms-law.mp4"), Duration.ofMinutes(18), Optional.empty())))
                .toRef();

        // Nothing is visible to students before publication (SRS 6.10).
        assertThrows(NotFoundException.class, () -> platform.contentAccess().open(fx.student, lesson));
        assertEquals(List.of(), platform.catalog().search(ContentQuery.everything()));

        // Steps 32-35: submit, review, confirm rights, publish.
        platform.publication().submitForReview(fx.creator, lesson);
        assertEquals(List.of(lesson), refs(platform.publication().reviewQueue(fx.admin)));
        fx.approveAndPublish(lesson);

        // The student who asked for new-content alerts hears about it (SRS 6.9) and finds it (FR-010, FR-011).
        assertEquals(NotificationCategory.NEW_CONTENT, platform.notifications().inbox(fx.student).getFirst().category());
        assertEquals(List.of(lesson), refs(platform.catalog().search(
                ContentQuery.everything().atLevel(fx.curriculum.level("S4")).onTopic(electricity))));

        // The student watches part of it; Learning records it through the ResourceAccessed event (FR-059, FR-014).
        platform.contentAccess().open(fx.student, lesson);
        platform.progress().savePosition(fx.student, lesson, Duration.ofMinutes(9));
        RecentItem recent = platform.dashboard().dashboard(fx.student).recent().getFirst();
        assertEquals(lesson, recent.resource());
        assertEquals(Optional.of(Duration.ofMinutes(9)), recent.resumeAt());

        // The administrator sees the usage and the audit trail of the review (SRS 7.3, 14.1).
        List<UsageLine> usage = platform.usage().usageReport(fx.admin, start, fx.clock.instant().plusSeconds(1)).lines();
        assertEquals(List.of(new UsageLine(lesson, "Ohm's law", 1, 1)), usage);
        List<String> reviewSteps = platform.audit().entries().stream()
                .filter(entry -> entry.target().equals(lesson.toString()))
                .map(AuditEntry::action)
                .toList();
        assertEquals(List.of("SUBMIT_FOR_REVIEW", "APPROVE", "CONFIRM_RIGHTS", "PUBLISH"), reviewSteps);
    }
}
