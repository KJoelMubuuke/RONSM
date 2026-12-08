package com.learningplatform.learning.domain;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;

/** A resource a student saved for later (FR-016, FR-026, FR-063; SRS 10.1 "Bookmarks"). */
public record Bookmark(UserId student, ResourceRef resource, Instant savedAt) {

    public Bookmark {
        Objects.requireNonNull(student, "student must not be null");
        Objects.requireNonNull(resource, "resource must not be null");
        Objects.requireNonNull(savedAt, "time must not be null");
    }
}
