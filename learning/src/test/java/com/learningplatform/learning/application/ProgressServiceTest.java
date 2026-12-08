package com.learningplatform.learning.application;

import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressServiceTest {

    private final LearningFixture fx = new LearningFixture();
    private final ProgressService progress = fx.progress;

    private List<ResourceRef> recent(int limit) {
        return progress.recentlyAccessed(fx.student, limit).stream().map(RecentItem::resource).toList();
    }

    @Nested
    class History { // FR-059, FR-060

        @Test
        void openingAResourceRecordsIt() {
            fx.opens(fx.student, fx.ohmsLaw);

            RecentItem item = progress.recentlyAccessed(fx.student, 10).getFirst();
            assertEquals(fx.ohmsLaw, item.resource());
            assertEquals("Ohm's law", item.title());
            assertEquals(fx.clock.instant(), item.lastAccessedAt());
        }

        @Test
        void recentResourcesAreNewestFirstAndListedOnce() {
            fx.opens(fx.student, fx.ohmsLaw);
            fx.opens(fx.student, fx.paper);
            fx.opens(fx.student, fx.ohmsLaw);

            assertEquals(List.of(fx.ohmsLaw, fx.paper), recent(10));
        }

        @Test
        void theListIsLimited() {
            fx.opens(fx.student, fx.ohmsLaw);
            fx.opens(fx.student, fx.circuits);
            fx.opens(fx.student, fx.paper);

            assertEquals(List.of(fx.paper, fx.circuits), recent(2));
        }

        @Test
        void studentsSeeOnlyTheirOwnHistory() {
            fx.opens(fx.otherStudent, fx.ohmsLaw);

            assertEquals(List.of(), recent(10));
        }

        @Test
        void historyBelongsToStudents() { // FR-059 "a registered student"
            assertThrows(AccessDeniedException.class, () -> progress.recentlyAccessed(fx.creator, 10));
        }
    }

    @Nested
    class ResumingLessons { // FR-014

        @Test
        void theLastViewingPositionIsRemembered() {
            fx.opens(fx.student, fx.ohmsLaw);

            progress.savePosition(fx.student, fx.ohmsLaw, Duration.ofMinutes(12));

            assertEquals(Duration.ofMinutes(12), progress.lessonProgress(fx.student, fx.ohmsLaw).orElseThrow().position());
            assertEquals(Optional.of(Duration.ofMinutes(12)), progress.recentlyAccessed(fx.student, 1).getFirst().resumeAt());
        }

        @Test
        void aPositionMustLieWithinTheLesson() {
            fx.opens(fx.student, fx.ohmsLaw);

            assertThrows(IllegalArgumentException.class,
                    () -> progress.savePosition(fx.student, fx.ohmsLaw, Duration.ofMinutes(21)));
            assertThrows(IllegalArgumentException.class,
                    () -> progress.savePosition(fx.student, fx.ohmsLaw, Duration.ofSeconds(-1)));
        }

        @Test
        void progressIsKeptOnlyForLessons() {
            fx.opens(fx.student, fx.paper);

            assertThrows(IllegalArgumentException.class,
                    () -> progress.savePosition(fx.student, fx.paper, Duration.ofMinutes(1)));
        }

        @Test
        void aLessonMustBeOpenedBeforeProgressIsSaved() { // A-28: opening is where access is checked
            assertThrows(IllegalStateException.class,
                    () -> progress.savePosition(fx.student, fx.circuits, Duration.ofMinutes(1)));
            assertThrows(IllegalStateException.class, () -> progress.markCompleted(fx.student, fx.circuits));
        }

        @Test
        void aLessonWithoutProgressHasNone() {
            assertEquals(Optional.empty(), progress.lessonProgress(fx.student, fx.ohmsLaw));
        }
    }

    @Nested
    class Completion { // FR-061

        @Test
        void aStudentMarksALessonCompleted() {
            fx.opens(fx.student, fx.ohmsLaw);

            progress.markCompleted(fx.student, fx.ohmsLaw);

            assertTrue(progress.lessonProgress(fx.student, fx.ohmsLaw).orElseThrow().completed());
            assertTrue(progress.recentlyAccessed(fx.student, 1).getFirst().completed());
        }

        @Test
        void openingALessonDoesNotCompleteIt() {
            fx.opens(fx.student, fx.ohmsLaw);

            assertFalse(progress.recentlyAccessed(fx.student, 1).getFirst().completed());
        }

        @Test
        void anotherStudentsCompletionIsNotMine() {
            fx.opens(fx.otherStudent, fx.ohmsLaw);
            progress.markCompleted(fx.otherStudent, fx.ohmsLaw);
            fx.opens(fx.student, fx.ohmsLaw);

            assertFalse(progress.recentlyAccessed(fx.student, 1).getFirst().completed());
        }
    }
}
