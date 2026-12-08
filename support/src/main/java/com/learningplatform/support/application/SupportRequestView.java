package com.learningplatform.support.application;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;
import com.learningplatform.support.api.SupportRequestId;
import com.learningplatform.support.domain.Resolution;
import com.learningplatform.support.domain.SupportCategory;
import com.learningplatform.support.domain.SupportRequest;
import com.learningplatform.support.domain.SupportStatus;

import java.time.Instant;
import java.util.Optional;

public record SupportRequestView(SupportRequestId id, UserId requester, SupportCategory category, String message,
                                 Optional<ResourceRef> relatedResource, SupportStatus status, Instant submittedAt,
                                 Optional<String> resolution, Optional<Instant> resolvedAt) {

    static SupportRequestView of(SupportRequest request) {
        return new SupportRequestView(request.id(), request.requester(), request.category(), request.message(),
                request.relatedResource(), request.status(), request.submittedAt(),
                request.resolution().map(Resolution::note), request.resolution().map(Resolution::resolvedAt));
    }
}
