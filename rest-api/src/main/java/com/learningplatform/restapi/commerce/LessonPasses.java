package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.sharedkernel.NotFoundException;

import java.util.Arrays;
import java.util.Locale;

/** A-52: lesson passes are bought like resources, as the kind {@code lesson-passes} with the plan as the id. */
final class LessonPasses {

    static final String KIND = "lesson-passes";

    private LessonPasses() {
    }

    static LessonPassPlan plan(String id) {
        return Arrays.stream(LessonPassPlan.values())
                .filter(plan -> plan.name().equals(id))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("No lesson pass '" + id + "': use DAILY, WEEKLY or MONTHLY"));
    }

    /** For example "Weekly lesson pass". */
    static String title(LessonPassPlan plan) {
        String word = plan.word();
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1) + " lesson pass";
    }
}
