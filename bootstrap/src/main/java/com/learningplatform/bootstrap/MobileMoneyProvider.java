package com.learningplatform.bootstrap;

import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.sharedkernel.Money;

import java.util.Optional;

/**
 * A company that takes MTN and Airtel Mobile Money payments for the platform (SRS 12.1 steps 5 to 7, A-43). Each
 * provider has its own API, so each has one adapter that implements this interface. {@link PaymentProviders} and the
 * checkout use only this interface, so adding a provider changes neither (open/closed).
 * <p>
 * As a {@link PaymentGateway}, a provider also says how a payment it started has ended (FR-045).
 */
interface MobileMoneyProvider extends PaymentGateway {

    /** The start of every reference this provider makes, which tells its payments apart from other providers'. */
    String prefix();

    /** A new reference for paying this purchase, starting with {@link #prefix()}. */
    String newReference(String purchaseId);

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
