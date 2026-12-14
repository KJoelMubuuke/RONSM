package com.learningplatform.restapi.commerce;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.commerce.application.TransactionAdminService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static com.learningplatform.restapi.commerce.PurchaseController.purchaseId;

/**
 * The administrator's side of payments (SRS 4.3, 14.1): every transaction with the student who made it (FR-068), and
 * refunds (FR-072). A refund made with the provider is recorded here; it removes the access it paid for (A-20, A-26).
 */
@RestController
@Transactional // one request, one transaction: a refund is never stored without its access removed
@RequestMapping("/api/admin/transactions")
class TransactionController {

    private final TransactionAdminService transactions;
    private final PurchaseService purchases;
    private final ProfileService profiles;
    private final ContentQueryService catalog;

    TransactionController(TransactionAdminService transactions, PurchaseService purchases, ProfileService profiles,
                          ContentQueryService catalog) {
        this.transactions = transactions;
        this.purchases = purchases;
        this.profiles = profiles;
        this.catalog = catalog;
    }

    /** Newest first. */
    @GetMapping
    List<PurchaseJson> all(Actor actor) {
        Map<UserId, PurchaseJson.Buyer> buyers = new HashMap<>();
        Function<UserId, PurchaseJson.Buyer> buyerOf = user -> buyers.computeIfAbsent(user, known -> buyer(actor, known));
        return transactions.allTransactions(actor).stream()
                .map(purchase -> PurchaseJson.of(purchase, catalog, buyerOf.apply(purchase.buyer())))
                .toList();
    }

    @GetMapping("/{id}")
    PurchaseJson one(Actor actor, @PathVariable String id) {
        actor.requireAnyOf(Role.ADMINISTRATOR); // the buyer reads it at /api/purchases/{id}, without this page's student
        PurchaseView purchase = purchases.purchase(actor, purchaseId(id));
        return PurchaseJson.of(purchase, catalog, buyer(actor, purchase.buyer()));
    }

    @PostMapping("/{id}/refund")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refund(Actor actor, @PathVariable String id) {
        transactions.refund(actor, purchaseId(id));
    }

    /** A buyer whose account was erased is shown by id only (SRS 16.3). */
    private PurchaseJson.Buyer buyer(Actor actor, UserId user) {
        try {
            return PurchaseJson.Buyer.from(profiles.profileOf(actor, user));
        } catch (NotFoundException erased) {
            return new PurchaseJson.Buyer(user.value().toString(), null, null);
        }
    }
}
