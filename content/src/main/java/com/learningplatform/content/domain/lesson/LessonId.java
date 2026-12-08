package com.learningplatform.content.domain.lesson;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.util.Objects;
import java.util.UUID;

/**
 * The unique identity of a Lesson.
 * Two LessonIds are equal when they wrap the same UUID.
 */
public record LessonId(UUID value) {

    public LessonId {
        Objects.requireNonNull(value, "LessonId value must not be null");
    }

    public static LessonId generate() {
        return new LessonId(UUID.randomUUID());
    }

    public ResourceRef toRef() {
        return new ResourceRef(ResourceType.LESSON, value);
    }
}
