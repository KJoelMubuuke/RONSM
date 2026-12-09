package com.learningplatform.restapi.http;

/** Checks on request fields, so a missing field gives 400 with its name instead of a server error. */
public final class Fields {

    private Fields() {
    }

    public static <T> T required(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException("Field '" + name + "' is required");
        }
        return value;
    }
}
