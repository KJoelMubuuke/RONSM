package com.learningplatform.commerce.application.port;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.sharedkernel.UserId;

import java.util.List;
import java.util.Optional;

public interface PurchaseRepository {

    void save(Purchase purchase);

    Optional<Purchase> findById(PurchaseId id);

    List<Purchase> findByBuyer(UserId buyer);

    /** FR-070: a transaction reference may pay for one purchase only. */
    Optional<Purchase> findByTransactionReference(String reference);

    List<Purchase> findAll();
}
