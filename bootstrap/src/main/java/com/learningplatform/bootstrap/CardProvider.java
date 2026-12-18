package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.Money;

/**
 * A provider that takes Visa and Mastercard cards (A-44). The student types their card details on the provider's own
 * secure page, never on the platform's, so card numbers never reach the platform. The provider then sends the student
 * back, and the platform asks it how the payment ended (FR-045).
 */
interface CardProvider extends PaymentProvider {

    /** Opens the provider's card page for this payment: answers the reference to keep and the page the student is sent to. */
    Opened startCheckout(Checkout checkout);

    /** One card payment: what to take, who pays, and where the provider sends the student back. */
    record Checkout(String reference, Money amount, String email, String fullName, String returnUrl) {
    }
}
