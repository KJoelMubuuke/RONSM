package com.learningplatform.support.domain;

import com.learningplatform.support.api.SupportCategory;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** A problem report or piece of feedback from a user, handled by an administrator (FR-052, FR-071, SRS 4.3). */
public final class SupportRequest {

    private final SupportRequestId id;
    private final UserId requester;
    private final SupportCategory category;
    private final String message;
    private final ResourceRef relatedResource;
    private final Instant submittedAt;
    private Resolution resolution;

    /** {@code relatedResource} may be null, except for a guide error, which must name the premium guide. */
    public SupportRequest(SupportRequestId id, UserId requester, SupportCategory category, String message,
                          ResourceRef relatedResource, Instant submittedAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.requester = Objects.requireNonNull(requester, "requester must not be null");
        this.category = Objects.requireNonNull(category, "category must not be null");
        this.message = Objects.requireNonNull(message, "message must not be null").strip();
        this.relatedResource = relatedResource;
        this.submittedAt = Objects.requireNonNull(submittedAt, "time must not be null");
        if (this.message.isEmpty()) {
            throw new IllegalArgumentException("A support request must describe the problem");
        }
        boolean namesAGuide = relatedResource != null && relatedResource.type() == ResourceType.PREMIUM_GUIDE;
        if (category == SupportCategory.GUIDE_ERROR && !namesAGuide) {
            throw new IllegalArgumentException("A guide error report must name the premium guide");
        }
    }

    /** Rebuilds a request read back from storage, resolved or not (SRS 7.3). {@code relatedResource} may be null. */
    public static SupportRequest restore(SupportRequestId id, UserId requester, SupportCategory category, String message,
                                         ResourceRef relatedResource, Instant submittedAt, Optional<Resolution> resolution) {
        SupportRequest request = new SupportRequest(id, requester, category, message, relatedResource, submittedAt);
        request.resolution = resolution.orElse(null);
        return request;
    }

    public void resolve(UserId resolvedBy, String note, Instant now) {
        if (resolution != null) {
            throw new IllegalStateException("Support request " + id.value() + " is already resolved");
        }
        resolution = new Resolution(resolvedBy, note, now);
    }

    public SupportStatus status() {
        return resolution == null ? SupportStatus.OPEN : SupportStatus.RESOLVED;
    }

    public SupportRequestId id() {
        return id;
    }

    public UserId requester() {
        return requester;
    }

    public SupportCategory category() {
        return category;
    }

    public String message() {
        return message;
    }

    public Optional<ResourceRef> relatedResource() {
        return Optional.ofNullable(relatedResource);
    }

    public Instant submittedAt() {
        return submittedAt;
    }

    public Optional<Resolution> resolution() {
        return Optional.ofNullable(resolution);
    }
}
