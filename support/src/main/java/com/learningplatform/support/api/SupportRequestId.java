package com.learningplatform.support.api;

import java.util.Objects;
import java.util.UUID;

public record SupportRequestId(UUID value) {

    public SupportRequestId {
        Objects.requireNonNull(value, "SupportRequestId value must not be null");
    }

    public static SupportRequestId generate() {
        return new SupportRequestId(UUID.randomUUID());
    }
}
