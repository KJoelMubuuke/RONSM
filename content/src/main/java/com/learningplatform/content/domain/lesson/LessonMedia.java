package com.learningplatform.content.domain.lesson;

import com.learningplatform.content.domain.StorageReference;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * The recorded video of a lesson (hosted on a video service, SRS 6.2 note), its duration (FR-012)
 * and an optional subtitles/transcript file (FR-017).
 */
public record LessonMedia(StorageReference video, Duration duration, Optional<StorageReference> transcript) {

    public LessonMedia {
        Objects.requireNonNull(video, "Lesson video must not be null");
        Objects.requireNonNull(duration, "Lesson duration must not be null");
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("Lesson duration must be positive");
        }
        transcript = transcript == null ? Optional.empty() : transcript;
    }
}
