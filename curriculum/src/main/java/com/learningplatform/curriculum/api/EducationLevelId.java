package com.learningplatform.curriculum.api;

import java.util.Objects;
import java.util.UUID;

public record EducationLevelId(UUID value) {

    public EducationLevelId {
        Objects.requireNonNull(value, "EducationLevelId value must not be null");
    }

    public static EducationLevelId generate() {
        return new EducationLevelId(UUID.randomUUID());
    }
}
