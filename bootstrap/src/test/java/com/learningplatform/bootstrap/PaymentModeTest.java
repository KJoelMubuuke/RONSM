package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.restapi.commerce.PaymentOptions;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which ways to pay are switched on (FR-065, SRS 20 item 57, A-38). Nothing can be paid until PLATFORM_PAYMENTS_MODE
 * says so, and the test provider answers only in test mode, so no guide is given away by a test payment on a
 * system that is not in test mode.
 */
class PaymentModeTest {

    private static final Actor STUDENT = new Actor(UserId.generate(), Role.STUDENT);

    @Test
    void withoutAModeNothingCanBePaid() {
        PaymentOptions options = PaymentOptions.forMode("", MobileMoneyCatalogue.modes());

        assertEquals(List.of(), options.methods());
        assertFalse(options.testMode());
    }

    @Test
    void theTestModeOffersMobileMoneyThroughTheTestProvider() {
        PaymentOptions options = PaymentOptions.forMode("test", MobileMoneyCatalogue.modes());

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY), options.methods());
        assertTrue(options.testMode());
    }

    @Test
    void theFlutterwaveModeOffersMobileMoneyForRealMoney() { // A-43
        PaymentOptions options = PaymentOptions.forMode("flutterwave", MobileMoneyCatalogue.modes());

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY), options.methods());
        assertFalse(options.testMode());
        assertEquals("flutterwave", options.provider());
        assertEquals("test", PaymentOptions.forMode("test", MobileMoneyCatalogue.modes()).provider());
    }

    @Test
    void anyProviderOfTheCatalogueIsAModeForRealMoney() { // open/closed: the options name no provider themselves
        PaymentOptions options = PaymentOptions.forMode("Acme", Set.of("acme"));

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY), options.methods());
        assertFalse(options.testMode());
        assertEquals("acme", options.provider());
    }

    @Test
    void anUnknownModeStopsTheStart() {
        assertThrows(IllegalArgumentException.class, () -> PaymentOptions.forMode("live", MobileMoneyCatalogue.modes()));
    }

    @Test
    void theTestProviderAnswersOnlyInTestMode() {
        TestPaymentProvider provider = new TestPaymentProvider(new FakePaymentGateway(), PaymentOptions.forMode("", MobileMoneyCatalogue.modes()));
        TestPaymentProvider.Start start = new TestPaymentProvider.Start(new TestPaymentProvider.Amount(BigDecimal.valueOf(5000), "UGX"));

        assertThrows(NotFoundException.class, () -> provider.start(STUDENT, start));
        assertThrows(NotFoundException.class, () -> provider.settle(STUDENT, "TEST-1", new TestPaymentProvider.Settle("SUCCEEDED")));
    }
}
