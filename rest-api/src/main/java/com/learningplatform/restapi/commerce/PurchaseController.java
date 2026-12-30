package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.content.application.ContentQueryService;
import com.learningplatform.restapi.content.ResourcePaths;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.learningplatform.restapi.http.Fields.id;
import static com.learningplatform.restapi.http.Fields.required;

/**
 * The student's side of buying a premium resource or a lesson pass, the kind {@code lesson-passes} (SRS 12.1, 12.2,
 * A-52):
 * <ol>
 *     <li>{@code POST /api/purchases} records the price shown (FR-044, FR-064);</li>
 *     <li>the provider's checkout gives a transaction reference, which {@code POST /api/purchases/{id}/payment}
 *     records; the server then asks the provider whether the money arrived (FR-045, FR-066);</li>
 *     <li>{@code POST /api/purchases/{id}/check} asks again while the payment is pending (SRS 12.2 step 14).</li>
 * </ol>
 * Access is granted only by a verified payment (SRS 7.3: payment confirmations cannot be forged by a client).
 */
@RestController
@Transactional // one request, one transaction: a completed purchase is never stored without its entitlement (FR-070)
class PurchaseController {

    public record Start(String kind, String id, String method) {
    }

    public record Payment(String transactionReference) {
    }

    private final PurchaseService purchases;
    private final ContentQueryService catalog;
    private final PaymentOptions options;

    PurchaseController(PurchaseService purchases, ContentQueryService catalog, PaymentOptions options) {
        this.purchases = purchases;
        this.catalog = catalog;
        this.options = options;
    }

    /** FR-065: the ways to pay that are switched on, and whether they are the test provider's (A-38). */
    @GetMapping("/api/payments/options")
    PaymentOptions options() {
        return options;
    }

    @PostMapping("/api/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseJson start(Actor actor, @RequestBody Start body) {
        String kind = required(body.kind(), "kind");
        String item = required(body.id(), "id");
        PurchaseId id = LessonPasses.KIND.equals(kind)
                ? purchases.initiateLessonPass(actor, LessonPasses.plan(item), options.require(body.method()))
                : purchases.initiatePurchase(actor, ResourcePaths.ref(kind, item), options.require(body.method()));
        return PurchaseJson.of(purchases.purchase(actor, id), catalog);
    }

    /** FR-068: the student's own purchases, newest first. */
    @GetMapping("/api/purchases")
    List<PurchaseJson> history(Actor actor) {
        return purchases.history(actor).stream().map(purchase -> PurchaseJson.of(purchase, catalog)).toList();
    }

    /** FR-050, FR-067: the receipt, for its buyer or an administrator. */
    @GetMapping("/api/purchases/{id}")
    PurchaseJson purchase(Actor actor, @PathVariable String id) {
        return PurchaseJson.of(purchases.purchase(actor, purchaseId(id)), catalog);
    }

    @PostMapping("/api/purchases/{id}/payment")
    PurchaseJson pay(Actor actor, @PathVariable String id, @RequestBody Payment body) {
        return PurchaseJson.of(purchases.submitPayment(actor, purchaseId(id),
                required(body.transactionReference(), "transactionReference")), catalog);
    }

    /** SRS 12.2 step 14; an administrator may ask too, to correct a purchase (FR-072). */
    @PostMapping("/api/purchases/{id}/check")
    PurchaseJson check(Actor actor, @PathVariable String id) {
        return PurchaseJson.of(purchases.refreshStatus(actor, purchaseId(id)), catalog);
    }

    /** The student gives up before paying (SRS 12.3). */
    @PostMapping("/api/purchases/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(Actor actor, @PathVariable String id) {
        purchases.cancel(actor, purchaseId(id));
    }

    static PurchaseId purchaseId(String id) {
        return new PurchaseId(id(id, "id"));
    }
}
