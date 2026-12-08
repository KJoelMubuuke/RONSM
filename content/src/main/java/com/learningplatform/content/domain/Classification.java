package com.learningplatform.content.domain;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;

import java.util.Objects;
import java.util.Optional;

/**
 * Where a resource sits in the content hierarchy: Education Level → Subject → Topic (SRS 5.3, 14.2 step 29).
 * The topic is optional because a whole question paper or guide spans many topics ("topic where applicable", 8.3).
 * Holds only ids: Curriculum owns levels, subjects and topics; Content refers to them by identity.
 */
public record Classification(EducationLevelId educationLevel, SubjectId subject, Optional<TopicId> topic) {

    public Classification {
        Objects.requireNonNull(educationLevel, "Education level must not be null");
        Objects.requireNonNull(subject, "Subject must not be null");
        topic = topic == null ? Optional.empty() : topic;
    }

    public static Classification of(EducationLevelId level, SubjectId subject) {
        return new Classification(level, subject, Optional.empty());
    }

    public static Classification of(EducationLevelId level, SubjectId subject, TopicId topic) {
        return new Classification(level, subject, Optional.of(topic));
    }
}
