package com.learningplatform.commerce.infrastructure;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryPurchaseRepository implements PurchaseRepository {

    private final Map<PurchaseId, Purchase> store = new ConcurrentHashMap<>();

    @Override
    public void save(Purchase purchase) {
        store.put(purchase.id(), purchase);
    }

    @Override
    public Optional<Purchase> findById(PurchaseId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Purchase> findByBuyer(UserId buyer) {
        return store.values().stream().filter(purchase -> purchase.buyer().equals(buyer)).toList();
    }

    @Override
    public Optional<Purchase> findByTransactionReference(String reference) {
        return store.values().stream()
                .filter(purchase -> purchase.transactionReference().map(reference::equals).orElse(false))
                .findFirst();
    }

    @Override
    public List<Purchase> findAll() {
        return List.copyOf(store.values());
    }
}
