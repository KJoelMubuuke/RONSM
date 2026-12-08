package com.learningplatform.content.domain.paper;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;

import java.util.Objects;
import java.util.UUID;

public record QuestionPaperId(UUID value) {

    public QuestionPaperId {
        Objects.requireNonNull(value, "QuestionPaperId value must not be null");
    }

    public static QuestionPaperId generate() {
        return new QuestionPaperId(UUID.randomUUID());
    }

    public ResourceRef toRef() {
        return new ResourceRef(ResourceType.QUESTION_PAPER, value);
    }
}
