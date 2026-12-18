package com.learningplatform.bootstrap;

import com.learningplatform.commerce.application.port.PaymentGateway;

import java.util.Optional;

/**
 * A company that takes payments for the platform (A-43, A-44). What every provider has in common: its references, and,
 * as a {@link PaymentGateway}, saying how a payment it started has ended (FR-045). What it can take is a separate
 * interface each, so a provider implements only what it supports (interface segregation): {@link MobileMoneyProvider}
 * and {@link CardProvider}.
 */
interface PaymentProvider extends PaymentGateway {

    /** The start of every reference this provider makes, which tells its payments apart from other providers'. */
    String prefix();

    /** A new reference for paying this purchase, starting with {@link #prefix()}. */
    String newReference(String purchaseId);

    /**
     * A payment the provider has started: the reference the purchase keeps, which the provider is later asked about,
     * and the provider's page the student opens, if any. Most providers keep the reference they were given; some name
     * the payment themselves (A-45), and then their name, with {@link #prefix()} in front, is kept.
     */
    record Opened(String reference, Optional<String> page) {
    }
}
