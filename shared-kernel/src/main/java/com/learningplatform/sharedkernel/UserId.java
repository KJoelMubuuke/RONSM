package com.learningplatform.sharedkernel;

import java.util.Objects;
import java.util.UUID;

/** Identity of a registered user. Shared because every module refers to users, but only Accounts creates them. */
public record UserId(UUID value) {

    public UserId {
        Objects.requireNonNull(value, "UserId value must not be null");
    }

    public static UserId generate() {
        return new UserId(UUID.randomUUID());
    }
}
