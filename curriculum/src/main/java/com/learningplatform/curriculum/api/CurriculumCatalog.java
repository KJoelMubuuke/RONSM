package com.learningplatform.curriculum.api;

/**
 * What other modules may ask the Curriculum module (its published contract).
 * Content uses it to check that a resource is classified under real levels, subjects and topics;
 * Accounts uses it to check a student's chosen level and subjects (FR-005, FR-006).
 */
public interface CurriculumCatalog {

    boolean educationLevelExists(EducationLevelId id);

    boolean subjectExists(SubjectId id);

    boolean topicBelongsToSubject(TopicId topic, SubjectId subject);
}
