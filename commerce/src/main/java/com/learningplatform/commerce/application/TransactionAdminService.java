package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.entitlements.api.EntitlementGrants;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The administrator's side of payments: monitor transactions, refunds, sales (SRS 4.3, 14.1, FR-068, FR-072). */
public final class TransactionAdminService {

    private final PurchaseRepository purchases;
    private final EntitlementGrants entitlementGrants;
    private final AuditTrail audit;
    private final Clock clock;

    public TransactionAdminService(PurchaseRepository purchases, EntitlementGrants entitlementGrants, AuditTrail audit,
                                   Clock clock) {
        this.purchases = Objects.requireNonNull(purchases);
        this.entitlementGrants = Objects.requireNonNull(entitlementGrants);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<PurchaseView> allTransactions(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return purchases.findAll().stream()
                .sorted(Comparator.comparing(Purchase::initiatedAt).reversed())
                .map(PurchaseView::of)
                .toList();
    }

    /** Records a refund made with the provider and removes the access it paid for (A-20, A-26). */
    public void refund(Actor actor, PurchaseId id) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        Purchase purchase = purchases.findById(id).orElseThrow(() -> new NotFoundException("No purchase " + id.value()));
        Instant now = clock.instant();
        purchase.refund(now);
        purchases.save(purchase);
        entitlementGrants.revokeForPurchase(id.asReference());
        audit.record(new AuditEntry(actor.userId(), "REFUND", id.asReference(), now));
    }

    public SalesReport salesReport(Actor actor, Instant from, Instant to) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("A report period cannot end (%s) before it starts (%s)".formatted(to, from));
        }
        record Key(ResourceRef resource, Currency currency) { }
        Map<Key, SalesLine> lines = new LinkedHashMap<>();
        for (Purchase purchase : purchases.findAll()) {
            Instant completedAt = purchase.completedAt().orElse(null);
            boolean counted = purchase.status() == PaymentStatus.COMPLETED
                    && !completedAt.isBefore(from) && completedAt.isBefore(to);
            if (counted) {
                Money price = purchase.price();
                lines.merge(new Key(purchase.resource(), price.currency()), new SalesLine(purchase.resource(), 1, price),
                        (a, b) -> new SalesLine(a.resource(), a.purchases() + b.purchases(), a.revenue().plus(b.revenue())));
            }
        }
        List<SalesLine> bestSellingFirst = lines.values().stream()
                .sorted(Comparator.comparing((SalesLine line) -> line.revenue().amount()).reversed()
                        .thenComparing(line -> line.resource().toString()))
                .toList();
        return new SalesReport(from, to, bestSellingFirst);
    }
}
