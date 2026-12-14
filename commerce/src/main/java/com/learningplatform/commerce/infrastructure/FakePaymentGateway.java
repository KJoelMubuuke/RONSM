package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stand-in for a payment provider, for tests and the demo. Tell it how a transaction went, then the
 * services ask it as they would ask the real provider. It also counts how often each transaction was checked.
 * <p>
 * It is also the test provider of the web checkout (A-38): {@link #start} begins a payment, which is pending, and
 * {@link #settle} says once how it ended, as a provider's sandbox does. It keeps payments in memory only.
 */
public final class FakePaymentGateway implements PaymentGateway {

    private final Map<String, PaymentCheck> transactions = new ConcurrentHashMap<>();
    private final Map<String, Integer> checks = new ConcurrentHashMap<>();

    public void succeeded(String reference, Money amount) {
        transactions.put(reference, new PaymentCheck(Outcome.SUCCEEDED, amount));
    }

    public void pending(String reference, Money amount) {
        transactions.put(reference, new PaymentCheck(Outcome.PENDING, amount));
    }

    public void failed(String reference) {
        transactions.put(reference, new PaymentCheck(Outcome.FAILED, null));
    }

    public void cancelled(String reference) {
        transactions.put(reference, new PaymentCheck(Outcome.CANCELLED, null));
    }

    /** Begins a test payment of this amount and returns its reference; the payment is pending until settled. */
    public String start(Money amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        String reference = "TEST-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase();
        pending(reference, amount);
        return reference;
    }

    /** Says how a pending test payment ended: SUCCEEDED, FAILED or CANCELLED. It keeps the amount it was started for. */
    public void settle(String reference, Outcome outcome) {
        Objects.requireNonNull(outcome, "outcome must not be null");
        if (outcome == Outcome.PENDING) {
            throw new IllegalArgumentException("A payment ends SUCCEEDED, FAILED or CANCELLED, not PENDING");
        }
        PaymentCheck payment = transactions.get(reference);
        if (payment == null) {
            throw new NotFoundException("No test payment " + reference);
        }
        PaymentCheck settled = new PaymentCheck(outcome, payment.amount());
        if (payment.outcome() != Outcome.PENDING || !transactions.replace(reference, payment, settled)) {
            throw new ConflictException("Test payment " + reference + " has already ended");
        }
    }

    public int checks(String reference) {
        return checks.getOrDefault(reference, 0);
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String transactionReference) {
        checks.merge(transactionReference, 1, Integer::sum);
        return Optional.ofNullable(transactions.get(transactionReference));
    }
}
