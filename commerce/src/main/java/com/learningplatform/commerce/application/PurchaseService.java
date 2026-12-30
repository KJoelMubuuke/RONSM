package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.application.port.LessonPassPrices;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentGateway;
import com.learningplatform.commerce.application.port.PurchaseRepository;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.commerce.domain.Purchase;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.entitlements.api.EntitlementGrants;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.EventPublisher;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import com.learningplatform.sharedkernel.Role;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The student's side of buying premium content: SRS 12.1 (successful purchase) and 12.2 (failed purchase).
 * <ol>
 *     <li>{@link #initiatePurchase} records the price shown to the student (FR-044, FR-064).</li>
 *     <li>The app runs the approved payment flow and gets a transaction reference (FR-065).</li>
 *     <li>{@link #submitPayment} records that reference and asks the provider whether the money arrived (FR-045, FR-066).</li>
 *     <li>Only then is access granted, once per purchase (FR-046, FR-070), and the purchase confirmed (FR-067).</li>
 * </ol>
 */
public final class PurchaseService {

    private static final Comparator<Purchase> NEWEST_FIRST = Comparator.comparing(Purchase::initiatedAt).reversed();

    private final PurchaseRepository purchases;
    private final PaymentGateway gateway;
    private final ContentCatalog catalog;
    private final LessonPassPrices passPrices;
    private final EntitlementQueries entitlementQueries;
    private final EntitlementGrants entitlementGrants;
    private final EventPublisher events;
    private final Clock clock;

    public PurchaseService(PurchaseRepository purchases, PaymentGateway gateway, ContentCatalog catalog,
                           LessonPassPrices passPrices, EntitlementQueries entitlementQueries, EntitlementGrants entitlementGrants,
                           EventPublisher events, Clock clock) {
        this.purchases = Objects.requireNonNull(purchases);
        this.gateway = Objects.requireNonNull(gateway);
        this.catalog = Objects.requireNonNull(catalog);
        this.passPrices = Objects.requireNonNull(passPrices);
        this.entitlementQueries = Objects.requireNonNull(entitlementQueries);
        this.entitlementGrants = Objects.requireNonNull(entitlementGrants);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    public PurchaseId initiatePurchase(Actor actor, ResourceRef resource, PaymentMethod method) {
        actor.requireAnyOf(Role.STUDENT);
        Money price = priceOf(resource);
        settleEarlierAttempts(actor, PurchaseItem.of(resource));
        if (entitlementQueries.hasAccess(actor.userId(), resource)) {
            throw new ConflictException("You already have access to " + resource);
        }
        Purchase purchase = new Purchase(PurchaseId.generate(), actor.userId(), resource, price, method, clock.instant());
        purchases.save(purchase);
        return purchase.id();
    }

    /**
     * A-52: a lesson pass at today's price. A student may buy one while another runs (it starts when that one ends),
     * but not while a payment for the same pass is still being confirmed (A-25).
     */
    public PurchaseId initiateLessonPass(Actor actor, LessonPassPlan plan, PaymentMethod method) {
        actor.requireAnyOf(Role.STUDENT);
        PurchaseItem item = PurchaseItem.of(plan);
        settleEarlierAttempts(actor, item);
        Purchase purchase = new Purchase(PurchaseId.generate(), actor.userId(), item, passPrices.priceOf(plan), method,
                clock.instant());
        purchases.save(purchase);
        return purchase.id();
    }

    /** The app reports the reference its payment flow returned; the provider is asked before anything is granted. */
    public PurchaseView submitPayment(Actor actor, PurchaseId id, String transactionReference) {
        Purchase purchase = require(id);
        requireBuyer(actor, purchase);
        purchases.findByTransactionReference(transactionReference.strip())
                .filter(other -> !other.id().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Transaction " + transactionReference + " already paid for another purchase");
                });
        purchase.recordTransaction(transactionReference, clock.instant());
        verify(purchase);
        return PurchaseView.of(purchase);
    }

    /** Ask the provider again about a pending payment (SRS 12.2 step 14). Administrators may do this to correct a purchase (FR-072). */
    public PurchaseView refreshStatus(Actor actor, PurchaseId id) {
        Purchase purchase = require(id);
        requireBuyerOrAdministrator(actor, purchase);
        if (purchase.status() == PaymentStatus.PENDING) {
            verify(purchase);
        }
        return PurchaseView.of(purchase);
    }

    /** The student gives up before paying. */
    public void cancel(Actor actor, PurchaseId id) {
        Purchase purchase = require(id);
        requireBuyer(actor, purchase);
        purchase.cancel(clock.instant());
        purchases.save(purchase);
    }

    /** The receipt for one purchase (FR-050, FR-067). */
    public PurchaseView purchase(Actor actor, PurchaseId id) {
        Purchase purchase = require(id);
        requireBuyerOrAdministrator(actor, purchase);
        return PurchaseView.of(purchase);
    }

    /** A-52: when the student's lesson passes stop opening premium lessons, if one runs now. */
    public Optional<Instant> lessonPassEnds(Actor actor) {
        return entitlementQueries.lessonPassEnds(actor.userId());
    }

    /** FR-068: the student's own transaction history. */
    public List<PurchaseView> history(Actor actor) {
        return purchases.findByBuyer(actor.userId()).stream().sorted(NEWEST_FIRST).map(PurchaseView::of).toList();
    }

    /** A resource is for sale only while it is published and premium; the price is the one displayed (FR-064). */
    private Money priceOf(ResourceRef resource) {
        ResourceSummary summary = catalog.find(resource)
                .filter(ResourceSummary::isPublished)
                .orElseThrow(() -> new NotFoundException("No resource for sale: " + resource));
        if (summary.accessLevel() != AccessLevel.PREMIUM) {
            throw new IllegalStateException(resource + " is free and is not sold");
        }
        if (resource.type() == ResourceType.LESSON) {
            throw new IllegalStateException("Premium lessons are opened with a lesson pass, not sold one by one (A-52)");
        }
        return summary.price().orElseThrow(() -> new IllegalStateException(resource + " has no price yet"));
    }

    /**
     * SRS 12.2 steps 13-14: before a retry, find out what happened to earlier attempts so the student is not
     * charged twice. Unpaid attempts are cancelled; pending ones are checked with the provider (A-25).
     */
    private void settleEarlierAttempts(Actor actor, PurchaseItem item) {
        for (Purchase earlier : purchases.findByBuyer(actor.userId())) {
            if (!earlier.item().equals(item) || !earlier.isOpen()) {
                continue;
            }
            if (earlier.status() == PaymentStatus.INITIATED) {
                earlier.cancel(clock.instant());
                purchases.save(earlier);
                continue;
            }
            verify(earlier);
            if (earlier.status() == PaymentStatus.PENDING) {
                throw new ConflictException("An earlier payment for " + item + " is still pending; check its status first");
            }
        }
    }

    /** The one place where a payment outcome is applied (A-22). */
    private void verify(Purchase purchase) {
        Instant now = clock.instant();
        Optional<PaymentCheck> check = gateway.check(purchase.method(), purchase.transactionReference().orElseThrow());
        if (check.isEmpty()) {
            purchase.fail(now); // the provider does not know this transaction
        } else {
            switch (check.get().outcome()) {
                case PENDING -> { }
                case SUCCEEDED -> {
                    if (purchase.price().equals(check.get().amount())) {
                        purchase.complete(now);
                    } else {
                        purchase.fail(now); // paid a different amount from the price recorded
                    }
                }
                case FAILED -> purchase.fail(now);
                case CANCELLED -> purchase.cancel(now);
            }
        }
        purchases.save(purchase);
        if (purchase.status() == PaymentStatus.COMPLETED) {
            String reference = purchase.id().asReference();
            switch (purchase.item()) {
                case PurchaseItem.ResourceItem bought -> entitlementGrants.grantForPurchase(purchase.buyer(), bought.resource(), reference);
                case PurchaseItem.LessonPassItem pass -> entitlementGrants.grantLessonPass(purchase.buyer(), pass.plan().length(), reference);
            }
            events.publish(new PurchaseCompleted(purchase.id(), purchase.buyer(), purchase.item(), purchase.price(), now));
        }
    }

    private Purchase require(PurchaseId id) {
        return purchases.findById(id).orElseThrow(() -> new NotFoundException("No purchase " + id.value()));
    }

    private static void requireBuyer(Actor actor, Purchase purchase) {
        if (!purchase.buyer().equals(actor.userId())) {
            throw new AccessDeniedException("Only the buyer may change " + purchase);
        }
    }

    private static void requireBuyerOrAdministrator(Actor actor, Purchase purchase) {
        if (!actor.isAdministrator()) {
            requireBuyer(actor, purchase);
        }
    }
}
