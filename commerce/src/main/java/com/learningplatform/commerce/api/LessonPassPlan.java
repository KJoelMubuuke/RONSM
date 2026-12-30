package com.learningplatform.commerce.api;

import com.learningplatform.sharedkernel.Money;

import java.time.Duration;
import java.util.Objects;

/**
 * A-52: the lesson passes on sale. Each opens every premium lesson, in every class, for its length. The standard
 * prices are the owner's; an administrator may change them in Platform Settings.
 */
public enum LessonPassPlan {
    DAILY("daily", Duration.ofDays(1), Money.of(1500, "UGX")),
    WEEKLY("weekly", Duration.ofDays(7), Money.of(8000, "UGX")),
    MONTHLY("monthly", Duration.ofDays(30), Money.of(25000, "UGX"));

    private final String word;
    private final Duration length;
    private final Money standardPrice;

    LessonPassPlan(String word, Duration length, Money standardPrice) {
        this.word = Objects.requireNonNull(word);
        this.length = Objects.requireNonNull(length);
        this.standardPrice = Objects.requireNonNull(standardPrice);
    }

    /** "daily", "weekly" or "monthly", as a message names the pass. */
    public String word() {
        return word;
    }

    public Duration length() {
        return length;
    }

    /** The price until an administrator sets another. */
    public Money standardPrice() {
        return standardPrice;
    }
}
