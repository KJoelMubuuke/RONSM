package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.commerce.domain.PaymentMethod;
import com.learningplatform.sharedkernel.Money;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stand-in for a payment provider, for tests and the demo. Tell it how a transaction went, then the
 * services ask it as they would ask the real provider. It also counts how often each transaction was checked.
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

    public int checks(String reference) {
        return checks.getOrDefault(reference, 0);
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String transactionReference) {
        checks.merge(transactionReference, 1, Integer::sum);
        return Optional.ofNullable(transactions.get(transactionReference));
    }
}
