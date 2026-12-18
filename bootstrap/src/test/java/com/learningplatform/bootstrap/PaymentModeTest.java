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
import java.util.Map;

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
        PaymentOptions options = PaymentOptions.forMode("", PaymentProviderCatalogue.methodsByMode());

        assertEquals(List.of(), options.methods());
        assertFalse(options.testMode());
    }

    @Test
    void theTestModeOffersMobileMoneyAndCardsThroughTheTestProvider() {
        PaymentOptions options = PaymentOptions.forMode("test", PaymentProviderCatalogue.methodsByMode());

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD), options.methods(), "A-44: cards can be tried too");
        assertTrue(options.testMode());
    }

    @Test
    void theFlutterwaveModeOffersMobileMoneyForRealMoney() { // A-43
        PaymentOptions options = PaymentOptions.forMode("flutterwave", PaymentProviderCatalogue.methodsByMode());

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY), options.methods());
        assertFalse(options.testMode());
        assertEquals("flutterwave", options.provider());
        assertEquals("test", PaymentOptions.forMode("test", PaymentProviderCatalogue.methodsByMode()).provider());
    }

    @Test
    void theJjumaModeOffersMobileMoneyAndCardsForRealMoney() { // A-45
        PaymentOptions options = PaymentOptions.forMode("jjuma", PaymentProviderCatalogue.methodsByMode());

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD), options.methods());
        assertFalse(options.testMode());
        assertEquals("jjuma", options.provider());
        assertTrue(PaymentProviderCatalogue.prefixes().contains("JJUMA-"));
    }

    @Test
    void anyProviderOfTheCatalogueIsAModeForRealMoney() { // open/closed: the options name no provider themselves
        PaymentOptions options = PaymentOptions.forMode("Acme",
                Map.of("acme", List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD)));

        assertEquals(List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD), options.methods(), "the methods the provider takes");
        assertFalse(options.testMode());
        assertEquals("acme", options.provider());
    }

    @Test
    void anUnknownModeStopsTheStart() {
        assertThrows(IllegalArgumentException.class, () -> PaymentOptions.forMode("live", PaymentProviderCatalogue.methodsByMode()));
    }

    @Test
    void theTestProviderAnswersOnlyInTestMode() {
        TestPaymentProvider provider = new TestPaymentProvider(new FakePaymentGateway(), PaymentOptions.forMode("", PaymentProviderCatalogue.methodsByMode()));
        TestPaymentProvider.Start start = new TestPaymentProvider.Start(new TestPaymentProvider.Amount(BigDecimal.valueOf(5000), "UGX"));

        assertThrows(NotFoundException.class, () -> provider.start(STUDENT, start));
        assertThrows(NotFoundException.class, () -> provider.settle(STUDENT, "TEST-1", new TestPaymentProvider.Settle("SUCCEEDED")));
    }
}
