package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;

import java.util.Objects;

/**
 * A topic within one subject, e.g. Physics → Electricity (SRS 5.2, 5.3, 10.2).
 * The subject is fixed at creation: a topic always belongs to exactly one subject.
 */
public final class Topic {

    private final TopicId id;
    private final SubjectId subjectId;
    private String name;

    public Topic(TopicId id, SubjectId subjectId, String name) {
        this.id = Objects.requireNonNull(id, "Topic id must not be null");
        this.subjectId = Objects.requireNonNull(subjectId, "A topic must belong to a subject");
        this.name = Names.require(name, "Topic name");
    }

    public void rename(String newName) {
        this.name = Names.require(newName, "Topic name");
    }

    public TopicId id() {
        return id;
    }

    public SubjectId subjectId() {
        return subjectId;
    }

    public String name() {
        return name;
    }
}
