package com.learningplatform.support.domain;

/** What a support request is about (A-32). */
public enum SupportCategory {
    /** FR-052: a mistake in a premium guide. */
    GUIDE_ERROR,
    /** FR-071: a payment that failed, was charged twice, or did not unlock the resource. */
    PAYMENT_PROBLEM,
    /** SRS 4.3: "Review feedback". */
    FEEDBACK,
    GENERAL
}
