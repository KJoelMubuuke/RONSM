package com.learningplatform.curriculum.api;

import java.util.Objects;
import java.util.UUID;

public record SubjectId(UUID value) {

    public SubjectId {
        Objects.requireNonNull(value, "SubjectId value must not be null");
    }

    public static SubjectId generate() {
        return new SubjectId(UUID.randomUUID());
    }
}
