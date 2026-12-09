package com.learningplatform.restapi.http;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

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

    /** A count such as a list's length: at least 1. */
    public static int positive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be at least 1, not " + value);
        }
        return value;
    }

    /** A fixed choice such as a role: the error lists the accepted values, so the app can show them. */
    public static <E extends Enum<E>> E oneOf(Class<E> choices, String value, String name) {
        String text = required(value, name);
        return Arrays.stream(choices.getEnumConstants())
                .filter(choice -> choice.name().equals(text))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Field '" + name + "' must be one of "
                        + Arrays.stream(choices.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "))));
    }
}
