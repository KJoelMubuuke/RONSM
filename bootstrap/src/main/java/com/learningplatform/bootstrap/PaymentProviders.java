package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The payment providers the platform knows, behind the one {@link PaymentGateway} the purchases ask (A-38, A-43, A-44).
 * Each payment is asked of the provider that started it, told by the start of its reference: a provider's own
 * {@link PaymentProvider#prefix() prefix}, or the test provider for every other reference.
 * <p>
 * It knows providers only through their interfaces, so a new provider is added without changing this class. The
 * provider switched on with {@link #use} takes the new payments of whatever it supports: Mobile Money, cards or both.
 */
public final class PaymentProviders implements PaymentGateway {

    private final FakePaymentGateway test;
    private final Set<String> knownPrefixes;
    private final List<PaymentProvider> connected = new CopyOnWriteArrayList<>();
    private volatile PaymentProvider inUse;

    /**
     * @param knownPrefixes the reference prefixes of every real provider the platform can use, switched on or not, so a
     *                      payment of one that is switched off waits instead of being asked of the test provider
     */
    PaymentProviders(FakePaymentGateway test, Set<String> knownPrefixes) {
        this.test = Objects.requireNonNull(test);
        this.knownPrefixes = Set.copyOf(knownPrefixes);
    }

    /** Connects this provider; from now on it takes the new payments of whatever it supports. */
    void use(PaymentProvider provider) {
        connected.add(Objects.requireNonNull(provider));
        inUse = provider;
    }

    /** The provider that takes new Mobile Money payments, if the one switched on takes them. */
    Optional<MobileMoneyProvider> mobileMoney() {
        return inUse instanceof MobileMoneyProvider mobileMoney ? Optional.of(mobileMoney) : Optional.empty();
    }

    /** The provider that takes new card payments, if the one switched on takes them. */
    Optional<CardProvider> card() {
        return inUse instanceof CardProvider card ? Optional.of(card) : Optional.empty();
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
        for (PaymentProvider provider : connected) {
            if (reference.startsWith(provider.prefix())) {
                return provider.check(method, reference);
            }
        }
        if (knownPrefixes.stream().anyMatch(reference::startsWith)) {
            // real money is never failed because a setting changed: the payment waits until its provider is back
            return Optional.of(new PaymentCheck(Outcome.PENDING, null));
        }
        return test.check(method, reference);
    }
}
