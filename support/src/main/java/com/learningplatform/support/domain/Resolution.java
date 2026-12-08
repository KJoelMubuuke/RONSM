package com.learningplatform.support.domain;

import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;

/** Who closed a request, what they did, and when. */
public record Resolution(UserId resolvedBy, String note, Instant resolvedAt) {

    public Resolution {
        Objects.requireNonNull(resolvedBy, "resolvedBy must not be null");
        Objects.requireNonNull(note, "resolution note must not be null");
        Objects.requireNonNull(resolvedAt, "time must not be null");
        note = note.strip();
        if (note.isEmpty()) {
            throw new IllegalArgumentException("A resolution must say what was done");
        }
    }
}
