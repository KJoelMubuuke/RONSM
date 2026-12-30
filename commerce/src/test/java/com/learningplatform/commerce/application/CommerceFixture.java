package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
import com.learningplatform.commerce.infrastructure.InMemoryLessonPassPrices;
import com.learningplatform.commerce.infrastructure.InMemoryPurchaseRepository;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.entitlements.application.EntitlementService;
import com.learningplatform.entitlements.infrastructure.InMemoryEntitlementRepository;
import com.learningplatform.entitlements.infrastructure.InMemoryLessonPassRepository;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.DomainEvent;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Wires the Commerce services the way bootstrap does, with in-memory adapters, the real Entitlements
 * module and a stub Content catalogue.
 */
final class CommerceFixture {

    static final Money PRICE = Money.of(5000, "UGX");

    final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T08:00:00Z"));
    final List<DomainEvent> events = new ArrayList<>();
    final List<AuditEntry> audit = new ArrayList<>();

    final StubCatalog catalog = new StubCatalog();
    final FakePaymentGateway gateway = new FakePaymentGateway();
    final EntitlementService entitlements = new EntitlementService(new InMemoryEntitlementRepository(), new InMemoryLessonPassRepository(), clock);
    final InMemoryPurchaseRepository purchaseRepository = new InMemoryPurchaseRepository();

    final InMemoryLessonPassPrices passPrices = new InMemoryLessonPassPrices();
    final LessonPassPricing passPricing = new LessonPassPricing(passPrices, audit::add, clock);
    final PurchaseService purchases = new PurchaseService(purchaseRepository, gateway, catalog, passPrices,
            entitlements, entitlements, events::add, clock);
    final TransactionAdminService transactions = new TransactionAdminService(purchaseRepository, entitlements,
            audit::add, clock);

    final Actor student = new Actor(UserId.generate(), Role.STUDENT);
    final Actor otherStudent = new Actor(UserId.generate(), Role.STUDENT);
    final Actor thirdStudent = new Actor(UserId.generate(), Role.STUDENT);
    final Actor creator = new Actor(UserId.generate(), Role.CONTENT_CREATOR);
    final Actor admin = new Actor(UserId.generate(), Role.ADMINISTRATOR);

    final ResourceRef guide = catalog.add(PublicationStatus.PUBLISHED, AccessLevel.PREMIUM, PRICE);

    private int transactionNumber = 0;

    String nextTransactionReference() {
        return "MM-" + (++transactionNumber);
    }

    PurchaseId start(Actor actor, ResourceRef resource) {
        clock.advance(Duration.ofMinutes(1));
        return purchases.initiatePurchase(actor, resource, PaymentMethod.MOBILE_MONEY);
    }

    /** SRS 12.1 steps 4-8 with a payment the provider confirms. Returns the purchase. */
    PurchaseId buy(Actor actor, ResourceRef resource, Money amount) {
        PurchaseId purchase = start(actor, resource);
        String reference = nextTransactionReference();
        gateway.succeeded(reference, amount);
        purchases.submitPayment(actor, purchase, reference);
        return purchase;
    }

    PurchaseId buy(Actor actor, ResourceRef resource) {
        return buy(actor, resource, PRICE);
    }

    PurchaseId startPass(Actor actor, LessonPassPlan plan) {
        clock.advance(Duration.ofMinutes(1));
        return purchases.initiateLessonPass(actor, plan, PaymentMethod.MOBILE_MONEY);
    }

    /** A-52: a lesson pass paid for and confirmed by the provider. Returns the purchase. */
    PurchaseId buyPass(Actor actor, LessonPassPlan plan, Money amount) {
        PurchaseId purchase = startPass(actor, plan);
        String reference = nextTransactionReference();
        gateway.succeeded(reference, amount);
        purchases.submitPayment(actor, purchase, reference);
        return purchase;
    }
}
