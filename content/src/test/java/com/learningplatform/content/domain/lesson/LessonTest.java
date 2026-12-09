package com.learningplatform.content.domain.lesson;

import com.learningplatform.content.api.LessonId;

import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.content.domain.TestData;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.function.Consumer;

import static com.learningplatform.content.api.PublicationStatus.APPROVED;
import static com.learningplatform.content.api.PublicationStatus.ARCHIVED;
import static com.learningplatform.content.api.PublicationStatus.DRAFT;
import static com.learningplatform.content.api.PublicationStatus.PUBLISHED;
import static com.learningplatform.content.api.PublicationStatus.SUBMITTED_FOR_REVIEW;
import static com.learningplatform.content.domain.TestData.CREATOR;
import static com.learningplatform.content.domain.TestData.NOW;
import static com.learningplatform.content.domain.TestData.details;
import static com.learningplatform.content.domain.TestData.video;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE;

/**
 * The original Lesson rules (moved here from the first Lesson module), plus the SRS fields a lesson
 * now needs (FR-011, FR-012). The workflow itself is shared by every resource type (SRS 6.10).
 */
class LessonTest {

    private static final String TITLE = "Introduction to Algebra";

    private static Lesson newLesson(LessonId id, String title) {
        return new Lesson(id, details(title), AccessLevel.FREE, video(Duration.ofMinutes(12)), CREATOR, NOW);
    }

    @Nested
    class Creation {

        @Test
        void newLessonIsADraftWithTheGivenIdAndTitle() {
            LessonId id = LessonId.generate();

            Lesson lesson = newLesson(id, TITLE);

            assertEquals(DRAFT, lesson.status());
            assertEquals(id, lesson.id());
            assertEquals(TITLE, lesson.details().title());
        }

        @Test
        void rejectsNullId() {
            assertThrows(NullPointerException.class, () -> newLesson(null, TITLE));
        }

        @Test
        void rejectsNullTitle() {
            assertThrows(NullPointerException.class, () -> newLesson(LessonId.generate(), null));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "\t\n"})
        void rejectsBlankTitle(String blankTitle) {
            assertThrows(IllegalArgumentException.class, () -> newLesson(LessonId.generate(), blankTitle));
        }

        /** FR-011 (filter lessons by topic) and FR-012 (display the topic) need every lesson to have one. */
        @Test
        void aLessonMustBeClassifiedUnderATopic() {
            assertThrows(IllegalArgumentException.class, () -> new Lesson(LessonId.generate(),
                    TestData.detailsWithoutTopic(TITLE), AccessLevel.FREE, video(Duration.ofMinutes(5)), CREATOR, NOW));
        }

        /** FR-012: lessons display their duration. */
        @Test
        void aLessonMustHaveAPositiveDuration() {
            assertThrows(IllegalArgumentException.class, () -> video(Duration.ZERO));
        }

        /** SRS 13.2 / 7.6: in the first release lessons are streamed; downloads are for documents. */
        @Test
        void lessonsAreStreamedNotDownloaded() {
            assertFalse(newLesson(LessonId.generate(), TITLE).isDownloadable());
        }
    }

    @Nested
    class ValidTransitions {

        @Test
        void submitForReviewMovesDraftToSubmittedForReview() {
            Lesson lesson = lessonIn(DRAFT);

            lesson.submitForReview();

            assertEquals(SUBMITTED_FOR_REVIEW, lesson.status());
        }

        @Test
        void approveMovesSubmittedForReviewToApproved() {
            Lesson lesson = lessonIn(SUBMITTED_FOR_REVIEW);

            lesson.approve();

            assertEquals(APPROVED, lesson.status());
        }

        @Test
        void requestChangesReturnsSubmittedForReviewToDraft() {
            Lesson lesson = lessonIn(SUBMITTED_FOR_REVIEW);

            lesson.requestChanges();

            assertEquals(DRAFT, lesson.status());
        }

        @Test
        void publishMovesApprovedToPublished() {
            Lesson lesson = lessonIn(APPROVED);

            lesson.publish(NOW);

            assertEquals(PUBLISHED, lesson.status());
        }

        @Test
        void archiveMovesPublishedToArchived() {
            Lesson lesson = lessonIn(PUBLISHED);

            lesson.archive(NOW);

            assertEquals(ARCHIVED, lesson.status());
        }

        @Test
        void lessonReturnedForChangesCanBeResubmittedAndPublished() {
            Lesson lesson = lessonIn(SUBMITTED_FOR_REVIEW);

            lesson.requestChanges();
            assertEquals(DRAFT, lesson.status());

            lesson.submitForReview();
            lesson.approve();
            lesson.publish(NOW);
            assertEquals(PUBLISHED, lesson.status());
        }
    }

    @Nested
    class InvalidTransitions {

        @ParameterizedTest(name = "rejected from {0}")
        @EnumSource(value = PublicationStatus.class, mode = EXCLUDE, names = "DRAFT")
        void submitForReviewIsOnlyAllowedFromDraft(PublicationStatus status) {
            assertRejectedWithoutStatusChange(status, Lesson::submitForReview);
        }

        @ParameterizedTest(name = "rejected from {0}")
        @EnumSource(value = PublicationStatus.class, mode = EXCLUDE, names = "SUBMITTED_FOR_REVIEW")
        void approveIsOnlyAllowedFromSubmittedForReview(PublicationStatus status) {
            assertRejectedWithoutStatusChange(status, Lesson::approve);
        }

        @ParameterizedTest(name = "rejected from {0}")
        @EnumSource(value = PublicationStatus.class, mode = EXCLUDE, names = "SUBMITTED_FOR_REVIEW")
        void requestChangesIsOnlyAllowedFromSubmittedForReview(PublicationStatus status) {
            assertRejectedWithoutStatusChange(status, Lesson::requestChanges);
        }

        @ParameterizedTest(name = "rejected from {0}")
        @EnumSource(value = PublicationStatus.class, mode = EXCLUDE, names = "APPROVED")
        void publishIsOnlyAllowedFromApproved(PublicationStatus status) {
            assertRejectedWithoutStatusChange(status, lesson -> lesson.publish(NOW));
        }

        @ParameterizedTest(name = "rejected from {0}")
        @EnumSource(value = PublicationStatus.class, mode = EXCLUDE, names = "PUBLISHED")
        void archiveIsOnlyAllowedFromPublished(PublicationStatus status) {
            assertRejectedWithoutStatusChange(status, lesson -> lesson.archive(NOW));
        }

        private void assertRejectedWithoutStatusChange(PublicationStatus status, Consumer<Lesson> action) {
            Lesson lesson = lessonIn(status);

            assertThrows(IllegalStateException.class, () -> action.accept(lesson));

            assertEquals(status, lesson.status(), "a rejected action must leave the status unchanged");
        }
    }

    /**
     * Builds a lesson in the given status by walking the real lifecycle,
     * the same way any caller would have to.
     */
    private static Lesson lessonIn(PublicationStatus status) {
        Lesson lesson = newLesson(LessonId.generate(), TITLE);
        lesson.confirmDistributionRights(NOW); // a precondition of publishing (SRS 16.1), not of the other steps
        switch (status) {
            case DRAFT -> { }
            case SUBMITTED_FOR_REVIEW -> lesson.submitForReview();
            case APPROVED -> {
                lesson.submitForReview();
                lesson.approve();
            }
            case PUBLISHED -> {
                lesson.submitForReview();
                lesson.approve();
                lesson.publish(NOW);
            }
            case ARCHIVED -> {
                lesson.submitForReview();
                lesson.approve();
                lesson.publish(NOW);
                lesson.archive(NOW);
            }
        }
        assertEquals(status, lesson.status(), "test setup did not reach " + status);
        return lesson;
    }
}
