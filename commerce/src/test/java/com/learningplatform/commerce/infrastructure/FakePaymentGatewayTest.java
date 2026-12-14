package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static com.learningplatform.commerce.api.PaymentMethod.MOBILE_MONEY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The test provider that the web checkout uses until a real one is chosen (A-38): it starts a payment, which is
 * pending, and is told once how the payment ended, as a provider's sandbox is.
 */
class FakePaymentGatewayTest {

    private static final Money PRICE = Money.of(15_000, "UGX");

    private final FakePaymentGateway gateway = new FakePaymentGateway();

    @Test
    void aStartedPaymentIsPendingForItsAmount() {
        String reference = gateway.start(PRICE);

        assertTrue(reference.startsWith("TEST-"), reference);
        assertEquals(Optional.of(new PaymentCheck(Outcome.PENDING, PRICE)), gateway.check(MOBILE_MONEY, reference));
    }

    @Test
    void everyPaymentHasItsOwnReference() {
        assertNotEquals(gateway.start(PRICE), gateway.start(PRICE));
    }

    @Test
    void settlingAPaymentKeepsItsAmount() {
        String reference = gateway.start(PRICE);

        gateway.settle(reference, Outcome.SUCCEEDED);

        assertEquals(Optional.of(new PaymentCheck(Outcome.SUCCEEDED, PRICE)), gateway.check(MOBILE_MONEY, reference));
    }

    @Test
    void aPaymentIsSettledOnlyOnce() {
        String reference = gateway.start(PRICE);
        gateway.settle(reference, Outcome.FAILED);

        assertThrows(ConflictException.class, () -> gateway.settle(reference, Outcome.SUCCEEDED));
        assertEquals(Outcome.FAILED, gateway.check(MOBILE_MONEY, reference).orElseThrow().outcome());
    }

    @Test
    void anUnknownPaymentCannotBeSettled() {
        assertThrows(NotFoundException.class, () -> gateway.settle("TEST-unknown", Outcome.SUCCEEDED));
    }

    @Test
    void aPaymentEndsInSuccessFailureOrCancellation() {
        String reference = gateway.start(PRICE);

        assertThrows(IllegalArgumentException.class, () -> gateway.settle(reference, Outcome.PENDING));
    }
}
