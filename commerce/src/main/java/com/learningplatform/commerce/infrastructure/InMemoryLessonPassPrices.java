package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.application.port.LessonPassPrices;
import com.learningplatform.sharedkernel.Money;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Prices an administrator set, in memory; every other pass costs its standard price. */
public final class InMemoryLessonPassPrices implements LessonPassPrices {

    private final Map<LessonPassPlan, Money> changed = new ConcurrentHashMap<>();

    @Override
    public Money priceOf(LessonPassPlan plan) {
        return changed.getOrDefault(plan, plan.standardPrice());
    }

    @Override
    public void change(LessonPassPlan plan, Money price) {
        changed.put(Objects.requireNonNull(plan), Objects.requireNonNull(price));
    }
}
