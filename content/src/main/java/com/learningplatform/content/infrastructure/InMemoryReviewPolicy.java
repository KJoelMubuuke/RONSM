package com.learningplatform.content.infrastructure;

import com.learningplatform.content.application.port.ReviewPolicy;

/** The review setting held in memory, for tests and the in-memory platform. */
public final class InMemoryReviewPolicy implements ReviewPolicy {

    private volatile boolean required = true;

    @Override
    public boolean premiumGuideReviewRequired() {
        return required;
    }

    @Override
    public void requirePremiumGuideReview(boolean required) {
        this.required = required;
    }
}
