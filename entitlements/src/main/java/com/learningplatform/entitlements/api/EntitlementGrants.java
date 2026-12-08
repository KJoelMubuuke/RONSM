package com.learningplatform.entitlements.api;

import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.UserId;

/**
 * Write side of entitlements, used by Commerce once a payment is verified (SRS 12.1 step 8).
 * The purchase reference makes grants idempotent: the same purchase never grants twice (FR-070).
 */
public interface EntitlementGrants {

    void grantForPurchase(UserId user, ResourceRef resource, String purchaseReference);

    void revokeForPurchase(String purchaseReference);
}
