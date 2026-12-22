package com.learningplatform.learning.infrastructure;

import com.learningplatform.learning.application.port.LessonProgressRepository;
import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Lesson progress in PostgreSQL, table {@code learning.lesson_progress} (FR-014, FR-061). Lessons only. */
public final class JdbcLessonProgressRepository implements LessonProgressRepository {

    private static final RowMapper<LessonProgress> PROGRESS = (row, number) -> LessonProgress.restore(
            new UserId(row.getObject("student_id", UUID.class)),
            new ResourceRef(ResourceType.LESSON, row.getObject("lesson_id", UUID.class)),
            Duration.ofNanos(row.getLong("position_nanos")),
            Optional.ofNullable(row.getObject("completed_at", OffsetDateTime.class)).map(OffsetDateTime::toInstant),
            row.getObject("updated_at", OffsetDateTime.class).toInstant());

    private final JdbcClient jdbc;

    public JdbcLessonProgressRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public void save(LessonProgress progress) {
        jdbc.sql("""
                        insert into learning.lesson_progress (student_id, lesson_id, position_nanos, completed_at, updated_at)
                        values (:student, :lesson, :position, :completedAt, :updatedAt)
                        on conflict (student_id, lesson_id) do update set
                            position_nanos = excluded.position_nanos, completed_at = excluded.completed_at,
                            updated_at = excluded.updated_at""")
                .param("student", progress.student().value())
                .param("lesson", progress.lesson().id())
                .param("position", progress.position().toNanos())
                .param("completedAt", progress.completedAt().map(JdbcLessonProgressRepository::utc).orElse(null))
                .param("updatedAt", utc(progress.updatedAt()))
                .update();
    }

    @Override
    public Optional<LessonProgress> find(UserId student, ResourceRef lesson) {
        if (lesson.type() != ResourceType.LESSON) {
            return Optional.empty(); // progress is kept for lessons only
        }
        return jdbc.sql("select * from learning.lesson_progress where student_id = :student and lesson_id = :lesson")
                .param("student", student.value())
                .param("lesson", lesson.id())
                .query(PROGRESS).optional();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Override
    public void forget(UserId user) {
        jdbc.sql("delete from learning.lesson_progress where student_id = :user").param("user", user.value()).update();
    }
}
