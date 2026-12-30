package com.learningplatform.commerce.api;

import com.learningplatform.sharedkernel.ResourceRef;

import java.util.Objects;

/** What one purchase buys: one premium resource to keep (A-23), or a lesson pass (A-52). */
public sealed interface PurchaseItem {

    static PurchaseItem of(ResourceRef resource) {
        return new ResourceItem(resource);
    }

    static PurchaseItem of(LessonPassPlan plan) {
        return new LessonPassItem(plan);
    }

    /** One premium resource, the student's to keep (A-18). */
    record ResourceItem(ResourceRef resource) implements PurchaseItem {
        public ResourceItem {
            Objects.requireNonNull(resource, "A purchase must name the resource bought");
        }

        @Override
        public String toString() {
            return resource.toString();
        }
    }

    /** A lesson pass: every premium lesson, for the plan's length. */
    record LessonPassItem(LessonPassPlan plan) implements PurchaseItem {
        public LessonPassItem {
            Objects.requireNonNull(plan, "A lesson pass purchase must name its plan");
        }

        @Override
        public String toString() {
            return "lesson-pass:" + plan.name();
        }
    }
}
