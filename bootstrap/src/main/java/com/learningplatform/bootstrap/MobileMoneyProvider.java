package com.learningplatform.bootstrap;

import com.learningplatform.sharedkernel.Money;

import java.util.Optional;

/**
 * A provider that takes MTN and Airtel Mobile Money (SRS 12.1 steps 5 to 7, A-43). Each provider has its own API, so each
 * has one adapter that implements this interface. {@link PaymentProviders} and the checkout use only the interfaces, so
 * adding a provider changes neither (open/closed).
 */
interface MobileMoneyProvider extends PaymentProvider {

    /**
     * Starts the charge. Answers the provider's page the student opens to confirm, or empty when the PIN prompt goes
     * straight to their phone.
     */
    Optional<String> start(Charge charge);

    /** One charge: what to take, from which number and network, and where the provider sends the student back. */
    record Charge(String reference, Money amount, String email, String phoneNumber, String network, String fullName,
                  String returnUrl) {
    }
}
