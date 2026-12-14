package com.learningplatform.bootstrap;

import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.restapi.commerce.PaymentOptions;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

/**
 * The test provider's checkout (A-38), which stands where a real provider's would be until one is chosen
 * (SRS 20 item 57). {@code POST /api/test-payments} begins a pending payment and gives its reference, which the
 * student's purchase then records; {@code POST /api/test-payments/{reference}} says how it ended. The platform still
 * asks the provider before granting anything, exactly as it will ask a real one.
 * <p>
 * Both need a signed-in user. It lives here, not in the REST adapter, because it drives the {@link FakePaymentGateway}
 * adapter directly. It answers 404 unless PLATFORM_PAYMENTS_MODE is {@code test}, so no guide can be had for a test
 * payment otherwise.
 */
@RestController
@RequestMapping("/api/test-payments")
class TestPaymentProvider {

    public record Amount(BigDecimal amount, String currency) {
    }

    public record Start(Amount amount) {
    }

    public record Started(String reference) {
    }

    /** SUCCEEDED, FAILED or CANCELLED. */
    public record Settle(String outcome) {
    }

    private final FakePaymentGateway gateway;
    private final PaymentOptions options;

    TestPaymentProvider(FakePaymentGateway gateway, PaymentOptions options) {
        this.gateway = gateway;
        this.options = options;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Started start(Actor actor, @RequestBody Start body) {
        requireTestMode();
        Amount amount = body.amount();
        if (amount == null || amount.amount() == null || amount.currency() == null) {
            throw new IllegalArgumentException("amount.amount and amount.currency are required");
        }
        return new Started(gateway.start(new Money(amount.amount(), Currency.getInstance(amount.currency()))));
    }

    @PostMapping("/{reference}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void settle(Actor actor, @PathVariable("reference") String reference, @RequestBody Settle body) { // named: bootstrap is compiled without -parameters
        requireTestMode();
        Outcome outcome;
        try {
            outcome = Outcome.valueOf(Objects.requireNonNull(body.outcome()));
        } catch (IllegalArgumentException | NullPointerException unknown) {
            throw new IllegalArgumentException("outcome must be SUCCEEDED, FAILED or CANCELLED");
        }
        gateway.settle(reference, outcome);
    }

    private void requireTestMode() {
        if (!options.testMode()) {
            throw new NotFoundException("Test payments are off: PLATFORM_PAYMENTS_MODE is not test");
        }
    }
}
