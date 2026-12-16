package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;

import java.util.Objects;
import java.util.Optional;

/**
 * The payment providers the platform knows, behind the one {@link PaymentGateway} the purchases ask (A-38, A-43). Each
 * payment is asked of the provider that started it, told by its reference: Flutterwave's start with
 * {@value FlutterwaveGateway#PREFIX}, the test provider's with TEST-. Flutterwave joins at start-up when
 * PLATFORM_PAYMENTS_MODE is {@code flutterwave}.
 */
public final class PaymentProviders implements PaymentGateway {

    private final FakePaymentGateway test;
    private volatile FlutterwaveGateway flutterwave;

    PaymentProviders(FakePaymentGateway test) {
        this.test = Objects.requireNonNull(test);
    }

    void useFlutterwave(FlutterwaveGateway flutterwave) {
        this.flutterwave = Objects.requireNonNull(flutterwave);
    }

    Optional<FlutterwaveGateway> flutterwave() {
        return Optional.ofNullable(flutterwave);
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
        if (reference.startsWith(FlutterwaveGateway.PREFIX)) {
            FlutterwaveGateway current = flutterwave;
            // real money is never failed because a setting changed: the payment waits until Flutterwave is back
            return current == null ? Optional.of(new PaymentCheck(Outcome.PENDING, null)) : current.check(method, reference);
        }
        return test.check(method, reference);
    }
}
