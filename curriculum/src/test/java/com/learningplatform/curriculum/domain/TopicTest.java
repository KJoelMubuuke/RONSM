package com.learningplatform.curriculum.domain;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SRS 10.2: "One subject has many topics", so every topic belongs to exactly one subject. */
class TopicTest {

    @Test
    void aTopicMustBelongToASubject() {
        assertThrows(NullPointerException.class, () -> new Topic(TopicId.generate(), null, "Electricity"));
    }

    @Test
    void aTopicMustHaveAName() {
        assertThrows(IllegalArgumentException.class, () -> new Topic(TopicId.generate(), SubjectId.generate(), " "));
    }

    @Test
    void renamingKeepsTheTopicUnderItsSubject() {
        SubjectId physics = SubjectId.generate();
        Topic topic = new Topic(TopicId.generate(), physics, "Electric circuits");

        topic.rename("Electricity");

        assertEquals("Electricity", topic.name());
        assertEquals(physics, topic.subjectId());
    }
}
