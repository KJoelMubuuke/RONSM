package com.learningplatform.content.domain.guide;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.util.Objects;
import java.util.UUID;

public record PremiumGuideId(UUID value) {

    public PremiumGuideId {
        Objects.requireNonNull(value, "PremiumGuideId value must not be null");
    }

    public static PremiumGuideId generate() {
        return new PremiumGuideId(UUID.randomUUID());
    }

    public ResourceRef toRef() {
        return new ResourceRef(ResourceType.PREMIUM_GUIDE, value);
    }
}
