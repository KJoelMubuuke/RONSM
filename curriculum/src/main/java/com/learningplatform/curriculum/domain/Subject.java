package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.SubjectId;

import java.util.Objects;

/**
 * A school subject such as Mathematics or Physics (SRS 5.2).
 * An entity, not an enum: administrators create subjects at runtime (SRS 6.10, 21.6).
 */
public final class Subject {

    private final SubjectId id;
    private String name;

    public Subject(SubjectId id, String name) {
        this.id = Objects.requireNonNull(id, "Subject id must not be null");
        this.name = Names.require(name, "Subject name");
    }

    public void rename(String newName) {
        this.name = Names.require(newName, "Subject name");
    }

    public SubjectId id() {
        return id;
    }

    public String name() {
        return name;
    }
}
