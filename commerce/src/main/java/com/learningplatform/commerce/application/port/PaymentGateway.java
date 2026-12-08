package com.learningplatform.commerce.application.port;

import com.learningplatform.commerce.domain.PaymentMethod;

import java.util.Optional;

/**
 * Server-side verification with the payment provider or app-store billing service (FR-045, FR-066,
 * SRS 7.3 "validate payment confirmations on the server"). The student's app reports only a transaction
 * reference; whether money arrived is always asked here, so a client cannot forge a confirmation (SRS 17.2).
 * <p>
 * Real adapters (Google Play Developer API, App Store Server API, a mobile-money gateway) are added
 * once the approved providers are chosen (SRS 20 item 57).
 */
public interface PaymentGateway {

    /** What the provider says about this transaction, or empty if it does not know it. */
    Optional<PaymentCheck> check(PaymentMethod method, String transactionReference);
}
