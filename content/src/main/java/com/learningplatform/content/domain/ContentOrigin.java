package com.learningplatform.content.domain;

/**
 * SRS 16.1: "The platform must distinguish original lessons, teacher-created resources, official examination
 * resources, third-party materials and licensed content."
 */
public enum ContentOrigin {
    ORIGINAL,
    TEACHER_CREATED,
    OFFICIAL_EXAMINATION,
    THIRD_PARTY,
    LICENSED
}
