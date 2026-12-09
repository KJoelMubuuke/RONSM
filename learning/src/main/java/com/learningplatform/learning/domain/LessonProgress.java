package com.learningplatform.learning.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** How far one student is through one lesson: where to resume (FR-014) and whether it is completed (FR-061). */
public final class LessonProgress {

    private final UserId student;
    private final ResourceRef lesson;
    private Duration position = Duration.ZERO;
    private Instant completedAt;
    private Instant updatedAt;

    public LessonProgress(UserId student, ResourceRef lesson, Instant now) {
        this.student = Objects.requireNonNull(student, "student must not be null");
        this.lesson = Objects.requireNonNull(lesson, "lesson must not be null");
        this.updatedAt = Objects.requireNonNull(now, "time must not be null");
        if (lesson.type() != ResourceType.LESSON) {
            throw new IllegalArgumentException("Progress is kept for lessons only, not " + lesson);
        }
    }

    /** Rebuilds progress read back from storage, so the student resumes where they stopped (SRS 7.3, FR-014). */
    public static LessonProgress restore(UserId student, ResourceRef lesson, Duration position,
                                         Optional<Instant> completedAt, Instant updatedAt) {
        LessonProgress progress = new LessonProgress(student, lesson, updatedAt);
        progress.recordPosition(position, updatedAt);
        progress.completedAt = completedAt.orElse(null);
        return progress;
    }

    /** The application checks the upper bound, which needs the lesson's duration from Content. */
    public void recordPosition(Duration position, Instant now) {
        Objects.requireNonNull(position, "position must not be null");
        if (position.isNegative()) {
            throw new IllegalArgumentException("A viewing position cannot be negative: " + position);
        }
        this.position = position;
        this.updatedAt = Objects.requireNonNull(now);
    }

    /** Once completed, a lesson stays completed; the first completion time is kept (A-31). */
    public void markCompleted(Instant now) {
        Objects.requireNonNull(now, "time must not be null");
        if (completedAt == null) {
            completedAt = now;
        }
        updatedAt = now;
    }

    public boolean isCompleted() {
        return completedAt != null;
    }

    public UserId student() {
        return student;
    }

    public ResourceRef lesson() {
        return lesson;
    }

    public Duration position() {
        return position;
    }

    public Optional<Instant> completedAt() {
        return Optional.ofNullable(completedAt);
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
