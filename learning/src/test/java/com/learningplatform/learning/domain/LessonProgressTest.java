package com.learningplatform.learning.domain;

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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LessonProgressTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofHours(1));
    private static final UserId STUDENT = UserId.generate();
    private static final ResourceRef LESSON = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());

    @Test
    void progressStartsAtTheBeginningAndNotCompleted() {
        LessonProgress progress = new LessonProgress(STUDENT, LESSON, NOW);

        assertEquals(Duration.ZERO, progress.position());
        assertFalse(progress.isCompleted());
        assertEquals(Optional.empty(), progress.completedAt());
    }

    @Test
    void onlyLessonsHaveProgress() { // FR-014, FR-061 are about lessons
        ResourceRef paper = new ResourceRef(ResourceType.QUESTION_PAPER, UUID.randomUUID());

        assertThrows(IllegalArgumentException.class, () -> new LessonProgress(STUDENT, paper, NOW));
    }

    @Test
    void theLastViewingPositionIsRemembered() { // FR-014
        LessonProgress progress = new LessonProgress(STUDENT, LESSON, NOW);

        progress.recordPosition(Duration.ofMinutes(7), LATER);

        assertEquals(Duration.ofMinutes(7), progress.position());
        assertEquals(LATER, progress.updatedAt());
    }

    @Test
    void aPositionCannotBeNegative() {
        LessonProgress progress = new LessonProgress(STUDENT, LESSON, NOW);

        assertThrows(IllegalArgumentException.class, () -> progress.recordPosition(Duration.ofSeconds(-1), LATER));
    }

    @Test
    void completionIsRecordedOnceAtTheFirstTime() { // FR-061
        LessonProgress progress = new LessonProgress(STUDENT, LESSON, NOW);

        progress.markCompleted(NOW);
        progress.markCompleted(LATER);

        assertTrue(progress.isCompleted());
        assertEquals(Optional.of(NOW), progress.completedAt());
    }

    @Test
    void rewatchingACompletedLessonKeepsItCompleted() {
        LessonProgress progress = new LessonProgress(STUDENT, LESSON, NOW);
        progress.markCompleted(NOW);

        progress.recordPosition(Duration.ofMinutes(2), LATER);

        assertTrue(progress.isCompleted());
        assertEquals(Duration.ofMinutes(2), progress.position());
    }

    /** SRS 7.3, FR-014, FR-061: progress read back from storage resumes where the student stopped. */
    @Test
    void storedProgressIsRestoredAndStillKeepsTheFirstCompletion() {
        LessonProgress progress = LessonProgress.restore(STUDENT, LESSON, Duration.ofMinutes(5), Optional.of(NOW), LATER);

        assertEquals(STUDENT, progress.student());
        assertEquals(LESSON, progress.lesson());
        assertEquals(Duration.ofMinutes(5), progress.position());
        assertTrue(progress.isCompleted());
        assertEquals(Optional.of(NOW), progress.completedAt());
        assertEquals(LATER, progress.updatedAt());

        progress.markCompleted(LATER.plusSeconds(60)); // A-31
        assertEquals(Optional.of(NOW), progress.completedAt());
    }

    @Test
    void storedProgressMustStillBeValid() {
        assertThrows(IllegalArgumentException.class,
                () -> LessonProgress.restore(STUDENT, LESSON, Duration.ofMinutes(-1), Optional.empty(), NOW));
        assertThrows(IllegalArgumentException.class, () -> LessonProgress.restore(STUDENT,
                new ResourceRef(ResourceType.ACADEMIC_MATERIAL, UUID.randomUUID()), Duration.ZERO, Optional.empty(), NOW));
    }
}
