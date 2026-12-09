package com.learningplatform.restapi.http;

import java.util.UUID;

/** Checks on request fields, so a missing or malformed field gives 400 with its name instead of a server error. */
public final class Fields {

    private Fields() {
    }

    public static <T> T required(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Field '" + name + "' is required");
        }
        return value;
    }

    /** Ids travel as UUID text, e.g. "3f2c...". */
    public static UUID id(String value, String name) {
        String text = required(value, name);
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException malformed) {
            throw new IllegalArgumentException("Field '" + name + "' is not a valid id: " + text);
        }
    }
}
