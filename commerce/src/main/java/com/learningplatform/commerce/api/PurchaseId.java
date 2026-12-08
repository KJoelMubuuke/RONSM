package com.learningplatform.commerce.api;

import java.util.Objects;
import java.util.UUID;

public record PurchaseId(UUID value) {

    public PurchaseId {
        Objects.requireNonNull(value, "PurchaseId value must not be null");
    }

    public static PurchaseId generate() {
        return new PurchaseId(UUID.randomUUID());
    }

    /** The text used where other modules record which purchase something came from (the entitlement source, audit). */
    public String asReference() {
        return "purchase:" + value;
    }
}
