package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.sharedkernel.Money;

import java.time.Duration;

/** A-52: one lesson pass on sale, for how long it opens premium lessons and at what price now. */
public record LessonPassOffer(LessonPassPlan plan, Duration length, Money price) {
}
