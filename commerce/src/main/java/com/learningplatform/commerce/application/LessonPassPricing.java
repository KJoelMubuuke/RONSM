package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.application.port.LessonPassPrices;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** A-52: the lesson passes on sale, and administrators setting their prices in Platform Settings (SRS 14.1). */
public final class LessonPassPricing {

    private final LessonPassPrices prices;
    private final AuditTrail audit;
    private final Clock clock;

    public LessonPassPricing(LessonPassPrices prices, AuditTrail audit, Clock clock) {
        this.prices = Objects.requireNonNull(prices);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Every pass, shortest first, at today's price. */
    public List<LessonPassOffer> offers() {
        return Arrays.stream(LessonPassPlan.values())
                .map(plan -> new LessonPassOffer(plan, plan.length(), prices.priceOf(plan)))
                .toList();
    }

    /** A purchase already started keeps the price it recorded (FR-049). Audited (SRS 17.2). */
    public void change(Actor actor, LessonPassPlan plan, Money price) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Objects.requireNonNull(price, "A price is required");
        if (!price.isPositive()) {
            throw new IllegalArgumentException("A lesson pass price must be above zero, got " + price);
        }
        prices.change(plan, price);
        audit.record(new AuditEntry(actor.userId(), "SET_LESSON_PASS_PRICE " + price, "lesson-pass:" + plan.name(),
                clock.instant()));
    }
}
