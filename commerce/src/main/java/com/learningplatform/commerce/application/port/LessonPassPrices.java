package com.learningplatform.commerce.application.port;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.sharedkernel.Money;

/** A-52: what each lesson pass costs now: its standard price until an administrator sets another. */
public interface LessonPassPrices {

    Money priceOf(LessonPassPlan plan);

    void change(LessonPassPlan plan, Money price);
}
