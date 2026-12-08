package com.learningplatform.content.domain;

import java.util.Objects;

/** Where a resource comes from and who to credit (SRS 14.2 step 32, 16.1; FR-036 "display source"). */
public record ContentSource(ContentOrigin origin, String attribution) {

    public ContentSource {
        Objects.requireNonNull(origin, "Content origin must not be null");
        Objects.requireNonNull(attribution, "Attribution must not be null");
        if (attribution.isBlank()) {
            throw new IllegalArgumentException("Attribution (source) must not be blank");
        }
    }
}
