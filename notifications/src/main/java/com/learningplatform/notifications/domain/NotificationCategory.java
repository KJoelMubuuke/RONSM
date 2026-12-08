package com.learningplatform.notifications.domain;

/** The kinds of notification listed in SRS 6.9. */
public enum NotificationCategory {
    /** New lessons, materials, question papers and premium guides. */
    NEW_CONTENT,
    /** Platform announcements. */
    ANNOUNCEMENT,
    /** FR-067. */
    PURCHASE_CONFIRMATION,
    /** Account-security events such as a password change. */
    ACCOUNT_SECURITY,
    /** Changes to purchased-resource availability. */
    PURCHASED_RESOURCE_CHANGE;

    /** SRS 6.9: "Users should be able to control optional promotional notifications" (A-33). */
    public boolean isPromotional() {
        return this == NEW_CONTENT;
    }
}
