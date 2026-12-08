package com.learningplatform.learning.application;

import com.learningplatform.learning.domain.LessonProgress;
import com.learningplatform.sharedkernel.ResourceRef;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public record LessonProgressView(ResourceRef lesson, Duration position, boolean completed, Optional<Instant> completedAt) {

    static LessonProgressView of(LessonProgress progress) {
        return new LessonProgressView(progress.lesson(), progress.position(), progress.isCompleted(), progress.completedAt());
    }
}
