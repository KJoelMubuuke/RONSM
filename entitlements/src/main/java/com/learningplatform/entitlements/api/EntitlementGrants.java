package com.learningplatform.entitlements.api;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;

/**
 * Write side of entitlements, used by Commerce once a payment is verified (SRS 12.1 step 8).
 * The purchase reference makes grants idempotent: the same purchase never grants twice (FR-070).
 */
public interface EntitlementGrants {

    void grantForPurchase(UserId user, ResourceRef resource, String purchaseReference);

    /**
     * A-52: a lesson pass of this length. It starts now, or when the student's current passes end if one is running,
     * so no paid day is lost.
     */
    void grantLessonPass(UserId user, Duration length, String purchaseReference);

    /** FR-072: takes back whatever this purchase granted, a resource or a lesson pass. */
    void revokeForPurchase(String purchaseReference);
}
