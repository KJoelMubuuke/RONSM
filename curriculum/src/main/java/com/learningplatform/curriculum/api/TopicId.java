package com.learningplatform.curriculum.api;

import java.util.Objects;
import java.util.UUID;

public record TopicId(UUID value) {

    public TopicId {
        Objects.requireNonNull(value, "TopicId value must not be null");
    }

    public static TopicId generate() {
        return new TopicId(UUID.randomUUID());
    }
}
