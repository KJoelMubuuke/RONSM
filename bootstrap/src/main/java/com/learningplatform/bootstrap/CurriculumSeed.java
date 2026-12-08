package com.learningplatform.bootstrap;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SecondaryStage;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.application.CurriculumService;
import com.learningplatform.sharedkernel.Actor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The first-release curriculum (assumptions A-01, A-05): Ugandan secondary levels S1-S6 and the four
 * subjects named in the SRS (2.1). Topics are left to administrators (FR-027).
 */
public final class CurriculumSeed {

    static final List<String> SUBJECTS = List.of("Mathematics", "Physics", "Chemistry", "Biology");

    private CurriculumSeed() {
    }

    /** Runs through the normal use cases, so the usual rules and the audit trail apply. */
    public static SeededCurriculum ugandaSecondary(CurriculumService curriculum, Actor administrator) {
        Map<String, EducationLevelId> levels = new LinkedHashMap<>();
        for (int year = 1; year <= 6; year++) {
            SecondaryStage stage = year <= 4 ? SecondaryStage.LOWER_SECONDARY : SecondaryStage.UPPER_SECONDARY;
            levels.put("S" + year, curriculum.addEducationLevel(administrator, "S" + year, "Senior " + year, stage));
        }
        Map<String, SubjectId> subjects = new LinkedHashMap<>();
        for (String name : SUBJECTS) {
            subjects.put(name, curriculum.createSubject(administrator, name));
        }
        return new SeededCurriculum(levels, subjects);
    }
}
