package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Any Mobile Money provider plugs in behind {@link PaymentProviders} without that class knowing its name: a new
 * provider is a new {@link MobileMoneyProvider}, and nothing that asks about payments changes (A-43).
 */
class PaymentProvidersTest {

    private static final Money PRICE = Money.of(5000, "UGX");

    private final FakePaymentGateway test = new FakePaymentGateway();

    /** A provider the platform has never heard of. Its payments' references start with ACME-. */
    private static final class Acme implements MobileMoneyProvider {

        final List<String> asked = new ArrayList<>();

        @Override
        public String prefix() {
            return "ACME-";
        }

        @Override
        public String newReference(String purchaseId) {
            return "ACME-" + purchaseId;
        }

        @Override
        public Opened start(Charge charge) {
            return new Opened(charge.reference(), Optional.empty());
        }

        @Override
        public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
            asked.add(reference);
            return Optional.of(new PaymentCheck(Outcome.SUCCEEDED, PRICE));
        }
    }

    @Test
    void anyProviderIsAskedAboutThePaymentsItStarted() {
        PaymentProviders providers = new PaymentProviders(test, Set.of());
        Acme acme = new Acme();
        providers.use(acme);

        assertEquals(Outcome.SUCCEEDED, providers.check(PaymentMethod.MOBILE_MONEY, "ACME-1").orElseThrow().outcome());
        assertEquals(List.of("ACME-1"), acme.asked);
    }

    @Test
    void theProviderInUseTakesNewMobileMoneyPayments() {
        PaymentProviders providers = new PaymentProviders(test, Set.of());
        assertTrue(providers.mobileMoney().isEmpty(), "no provider is switched on yet");

        Acme acme = new Acme();
        providers.use(acme);

        assertSame(acme, providers.mobileMoney().orElseThrow());
    }

    @Test
    void paymentsOfAKnownProviderThatIsSwitchedOffWaitInsteadOfFailing() {
        PaymentProviders providers = new PaymentProviders(test, Set.of("ACME-"));

        assertEquals(Outcome.PENDING, providers.check(PaymentMethod.MOBILE_MONEY, "ACME-1").orElseThrow().outcome(),
                "real money is never failed because a setting changed");
    }

    @Test
    void everyOtherPaymentIsAskedOfTheTestProvider() {
        test.succeeded("TEST-1", PRICE);
        PaymentProviders providers = new PaymentProviders(test, Set.of("ACME-"));
        providers.use(new Acme());

        assertEquals(Outcome.SUCCEEDED, providers.check(PaymentMethod.MOBILE_MONEY, "TEST-1").orElseThrow().outcome());
        assertEquals(1, test.checks("TEST-1"));
    }

    /** A provider that takes cards only. */
    private static final class Cards implements CardProvider {

        @Override
        public String prefix() {
            return "CARDS-";
        }

        @Override
        public String newReference(String purchaseId) {
            return "CARDS-" + purchaseId;
        }

        @Override
        public Opened startCheckout(Checkout checkout) {
            return new Opened(checkout.reference(), Optional.of("https://pay.example/" + checkout.reference()));
        }

        @Override
        public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
            return Optional.of(new PaymentCheck(Outcome.FAILED, PRICE));
        }
    }

    @Test
    void aCardProviderTakesCardPaymentsAndNoMobileMoney() { // interface segregation: each provider has what it supports
        PaymentProviders providers = new PaymentProviders(test, Set.of());
        Cards cards = new Cards();
        providers.use(cards);

        assertSame(cards, providers.card().orElseThrow());
        assertTrue(providers.mobileMoney().isEmpty());
        assertEquals(Outcome.FAILED, providers.check(PaymentMethod.CARD, "CARDS-1").orElseThrow().outcome());
    }

    @Test
    void aMobileMoneyProviderTakesNoCards() {
        PaymentProviders providers = new PaymentProviders(test, Set.of());
        providers.use(new Acme());

        assertTrue(providers.card().isEmpty());
    }
}
