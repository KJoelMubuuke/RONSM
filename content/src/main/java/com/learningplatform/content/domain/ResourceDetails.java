package com.learningplatform.content.domain;

import java.util.Objects;

/**
 * The descriptive part of any resource, entered at upload (SRS 14.2 steps 28, 29, 32).
 * Title rules are the original Lesson rules: never null, never blank.
 * Assumption A-15: the description may be empty.
 */
public record ResourceDetails(String title, String description, Classification classification, ContentSource source) {

    public ResourceDetails {
        Objects.requireNonNull(title, "Title must not be null");
        if (title.isBlank()) {
            throw new IllegalArgumentException("Title must not be blank");
        }
        description = description == null ? "" : description;
        Objects.requireNonNull(classification, "Classification must not be null");
        Objects.requireNonNull(source, "Source must not be null");
    }
}
