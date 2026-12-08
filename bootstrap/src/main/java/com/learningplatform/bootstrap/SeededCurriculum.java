package com.learningplatform.bootstrap;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;

import java.util.Map;
import java.util.Optional;

/** The ids created by {@link CurriculumSeed}, looked up by level code ("S4") or subject name ("Physics"). */
public record SeededCurriculum(Map<String, EducationLevelId> levels, Map<String, SubjectId> subjects) {

    public SeededCurriculum {
        levels = Map.copyOf(levels);
        subjects = Map.copyOf(subjects);
    }

    public EducationLevelId level(String code) {
        return Optional.ofNullable(levels.get(code))
                .orElseThrow(() -> new IllegalArgumentException("No seeded education level " + code));
    }

    public SubjectId subject(String name) {
        return Optional.ofNullable(subjects.get(name))
                .orElseThrow(() -> new IllegalArgumentException("No seeded subject " + name));
    }
}
