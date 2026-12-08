package com.learningplatform.commerce.application.port;

import com.learningplatform.sharedkernel.Money;

import java.util.Objects;

/** The provider's answer about one transaction: its state and the amount it covers. */
public record PaymentCheck(Outcome outcome, Money amount) {

    public enum Outcome { PENDING, SUCCEEDED, FAILED, CANCELLED }

    public PaymentCheck {
        Objects.requireNonNull(outcome, "outcome must not be null");
    }
}
