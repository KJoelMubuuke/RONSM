package com.learningplatform.content.domain;

import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Where a stored resource is in the publication workflow (SRS 6.10), as read back from storage.
 * Only the {@code restore} factories of the resource types use it; {@link Resource} checks that it is a
 * state the workflow could have reached.
 */
public record ResourceState(Optional<Money> price, PublicationStatus status, boolean distributionRightsConfirmed,
                            boolean featured, Instant updatedAt, Optional<Instant> publishedAt) {

    public ResourceState {
        Objects.requireNonNull(price, "Price must not be null (use Optional.empty())");
        Objects.requireNonNull(status, "Status must not be null");
        Objects.requireNonNull(updatedAt, "Update time must not be null");
        Objects.requireNonNull(publishedAt, "Publication time must not be null (use Optional.empty())");
    }
}
