package com.learningplatform.commerce.domain;

/**
 * The approved ways to pay (FR-065, SRS 6.8). Which ones are switched on depends on the
 * app-store rules confirmed before release (SRS 6.8, 20 item 57).
 */
public enum PaymentMethod {
    APP_STORE,
    GOOGLE_PLAY,
    MOBILE_MONEY
}
