package com.learningplatform.curriculum.api;

/** Read-only view of an education level, safe to hand to other modules and future API layers. */
public record EducationLevelView(EducationLevelId id, String code, String name, SecondaryStage stage) {
}
