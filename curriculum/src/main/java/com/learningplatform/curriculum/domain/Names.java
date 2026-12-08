package com.learningplatform.curriculum.domain;

import java.util.Locale;
import java.util.Objects;

/** Shared text rules for curriculum names (assumption A-06: surrounding spaces are not part of a name). */
public final class Names {

    private Names() {
    }

    public static String require(String value, String what) {
        Objects.requireNonNull(value, what + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException(what + " must not be blank");
        }
        return value.strip();
    }

    /** The form used to compare names for uniqueness: "Physics", " physics" and "PHYSICS" are the same name. */
    public static String comparable(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
