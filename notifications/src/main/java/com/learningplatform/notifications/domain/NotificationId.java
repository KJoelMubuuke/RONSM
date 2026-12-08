package com.learningplatform.notifications.domain;

import java.util.Objects;
import java.util.UUID;

public record NotificationId(UUID value) {

    public NotificationId {
        Objects.requireNonNull(value, "NotificationId value must not be null");
    }

    public static NotificationId generate() {
        return new NotificationId(UUID.randomUUID());
    }
}
