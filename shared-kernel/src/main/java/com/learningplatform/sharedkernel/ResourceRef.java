package com.learningplatform.sharedkernel;

import java.util.Objects;
import java.util.UUID;

/**
 * A reference to any learning resource, used by modules outside Content
 * (purchases, entitlements, bookmarks, history, notifications, support).
 * Content keeps its own typed ids (LessonId, ...) and converts with {@code toRef()}.
 */
public record ResourceRef(ResourceType type, UUID id) {

    public ResourceRef {
        Objects.requireNonNull(type, "ResourceRef type must not be null");
        Objects.requireNonNull(id, "ResourceRef id must not be null");
    }

    @Override
    public String toString() {
        return type + ":" + id;
    }
}
