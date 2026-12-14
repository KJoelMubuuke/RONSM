package com.learningplatform.content.application.port;

/**
 * Whether premium guides wait for an administrator's review before they may be published (A-42). SRS 6.10 asks for
 * review; the owner chose to let administrators turn it off for premium guides. Required until someone says otherwise.
 */
public interface ReviewPolicy {

    boolean premiumGuideReviewRequired();

    void requirePremiumGuideReview(boolean required);
}
