package com.learningplatform.learning.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;

/** One time a student opened or downloaded a resource (FR-059). History and usage reports are built from these. */
public record AccessRecord(UserId student, ResourceRef resource, Instant at) {

    public AccessRecord {
        Objects.requireNonNull(student, "student must not be null");
        Objects.requireNonNull(resource, "resource must not be null");
        Objects.requireNonNull(at, "time must not be null");
    }
}
