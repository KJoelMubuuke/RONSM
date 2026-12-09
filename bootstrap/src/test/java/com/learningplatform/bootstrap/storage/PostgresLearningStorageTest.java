package com.learningplatform.bootstrap.storage;

import com.learningplatform.learning.domain.AccessRecord;
import com.learningplatform.learning.domain.Bookmark;
import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.learning.infrastructure.JdbcAccessLog;
import com.learningplatform.learning.infrastructure.JdbcBookmarkRepository;
import com.learningplatform.learning.infrastructure.JdbcLessonProgressRepository;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Learning history, bookmarks and lesson progress in PostgreSQL (SRS 6.9, 10.1, FR-014, FR-016, FR-059 to FR-063). */
class PostgresLearningStorageTest {

    private static final Instant NOW = Instant.parse("2026-03-01T08:00:00Z");

    private final UserId student = UserId.generate();
    private final ResourceRef lesson = new ResourceRef(ResourceType.LESSON, UUID.randomUUID());
    private final ResourceRef paper = new ResourceRef(ResourceType.QUESTION_PAPER, UUID.randomUUID());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    /** FR-059: an append-only record of who opened what, and when. */
    @Nested
    class AccessRecords {

        private final JdbcAccessLog log = new JdbcAccessLog(TestDatabase.jdbc());

        @Test
        void aStudentsRecordsComeBackInTheOrderTheyWereAdded() {
            AccessRecord second = new AccessRecord(student, paper, NOW.plusSeconds(60));
            AccessRecord first = new AccessRecord(student, lesson, NOW);
            AccessRecord again = new AccessRecord(student, lesson, NOW);
            log.append(second);
            log.append(first);
            log.append(again);
            log.append(new AccessRecord(UserId.generate(), lesson, NOW));

            assertThat(log.findByStudent(student)).containsExactly(second, first, again);
        }

        /** The window includes its start and excludes its end, as the port says. */
        @Test
        void recordsAreFoundInATimeWindow() {
            AccessRecord atStart = new AccessRecord(student, lesson, NOW);
            AccessRecord inside = new AccessRecord(UserId.generate(), paper, NOW.plusSeconds(59));
            log.append(new AccessRecord(student, lesson, NOW.minusSeconds(1)));
            log.append(atStart);
            log.append(inside);
            log.append(new AccessRecord(student, paper, NOW.plusSeconds(60)));

            assertThat(log.findBetween(NOW, NOW.plusSeconds(60))).containsExactly(atStart, inside);
        }
    }

    /** FR-016, FR-026, FR-063. */
    @Nested
    class Bookmarks {

        private final JdbcBookmarkRepository bookmarks = new JdbcBookmarkRepository(TestDatabase.jdbc());

        @Test
        void aBookmarkComesBackAndIsFoundByStudent() {
            Bookmark saved = new Bookmark(student, lesson, NOW);
            Bookmark alsoSaved = new Bookmark(student, paper, NOW.plusSeconds(1));
            bookmarks.save(saved);
            bookmarks.save(alsoSaved);
            bookmarks.save(new Bookmark(UserId.generate(), lesson, NOW));

            assertThat(bookmarks.find(student, lesson)).contains(saved);
            assertThat(bookmarks.find(student, new ResourceRef(ResourceType.PREMIUM_GUIDE, lesson.id()))).isEmpty();
            assertThat(bookmarks.findByStudent(student)).containsExactlyInAnyOrder(saved, alsoSaved);
        }

        @Test
        void savingTheSameResourceAgainKeepsOneBookmark() {
            bookmarks.save(new Bookmark(student, lesson, NOW));
            Bookmark later = new Bookmark(student, lesson, NOW.plusSeconds(60));

            bookmarks.save(later);

            assertThat(bookmarks.findByStudent(student)).containsExactly(later);
        }

        @Test
        void aDeletedBookmarkIsGone() {
            bookmarks.save(new Bookmark(student, lesson, NOW));
            bookmarks.save(new Bookmark(student, paper, NOW));

            bookmarks.delete(student, lesson);
            bookmarks.delete(student, new ResourceRef(ResourceType.LESSON, UUID.randomUUID())); // nothing to delete

            assertThat(bookmarks.find(student, lesson)).isEmpty();
            assertThat(bookmarks.findByStudent(student)).extracting(Bookmark::resource).containsExactly(paper);
        }
    }

    /** FR-014, FR-061. */
    @Nested
    class LessonProgressRecords {

        private final JdbcLessonProgressRepository progress = new JdbcLessonProgressRepository(TestDatabase.jdbc());

        @Test
        void newProgressComesBackWithEveryField() {
            LessonProgress started = new LessonProgress(student, lesson, NOW);

            progress.save(started);

            assertThat(progress.find(student, lesson)).get().usingRecursiveComparison().isEqualTo(started);
        }

        @Test
        void thePositionAndTheCompletionAreKept() {
            LessonProgress watching = new LessonProgress(student, lesson, NOW);
            progress.save(watching);

            watching.recordPosition(Duration.ofMinutes(7).plusMillis(250), NOW.plusSeconds(420));
            watching.markCompleted(NOW.plusSeconds(600));
            progress.save(watching);

            assertThat(progress.find(student, lesson)).get().usingRecursiveComparison().isEqualTo(watching);
        }

        @Test
        void progressBelongsToOneStudentAndOneLesson() {
            progress.save(new LessonProgress(student, lesson, NOW));

            assertThat(progress.find(UserId.generate(), lesson)).isEmpty();
            assertThat(progress.find(student, new ResourceRef(ResourceType.LESSON, UUID.randomUUID()))).isEmpty();
            assertThat(progress.find(student, new ResourceRef(ResourceType.PREMIUM_GUIDE, lesson.id()))).isEmpty();
        }
    }
}
