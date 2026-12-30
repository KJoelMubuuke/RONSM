package com.learningplatform.restapi.commerce;

import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.ResourceRef;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A purchase as the student's receipt and history, and the administrator's transactions, show it (FR-050, FR-067,
 * FR-068). The title is the resource's title now, or the pass's name (A-52); {@code buyer} is filled for administrators
 * only.
 */
public record PurchaseJson(String id, String type, String resourceId, String title, Price price, String method,
                           String status, String transactionReference, String initiatedAt, String updatedAt,
                           String completedAt, Buyer buyer) {

    /** The type of a lesson pass purchase (A-52); a resource's purchase has the resource's type. */
    static final String LESSON_PASS = "LESSON_PASS";

    public record Price(BigDecimal amount, String currency) {

        static Price from(Money money) {
            return new Price(money.amount(), money.currency().getCurrencyCode());
        }
    }

    /** The student who paid, for the administrator (SRS 14.1). */
    public record Buyer(String id, String contact, String displayName) {

        static Buyer from(ProfileView profile) {
            return new Buyer(profile.userId().value().toString(), profile.contact(), profile.displayName().orElse(null));
        }
    }

    static PurchaseJson of(PurchaseView purchase, ContentCatalog catalog) {
        return of(purchase, catalog, null);
    }

    static PurchaseJson of(PurchaseView purchase, ContentCatalog catalog, Buyer buyer) {
        String type;
        String itemId;
        String title;
        switch (purchase.item()) {
            case PurchaseItem.ResourceItem(ResourceRef resource) -> {
                type = resource.type().name();
                itemId = resource.id().toString();
                title = catalog.find(resource).map(ResourceSummary::title).orElse(null);
            }
            case PurchaseItem.LessonPassItem(LessonPassPlan plan) -> {
                type = LESSON_PASS;
                itemId = plan.name();
                title = LessonPasses.title(plan);
            }
        }
        return new PurchaseJson(
                purchase.id().value().toString(),
                type,
                itemId,
                title,
                Price.from(purchase.price()),
                purchase.method().name(),
                purchase.status().name(),
                purchase.transactionReference().orElse(null),
                purchase.initiatedAt().toString(),
                purchase.updatedAt().toString(),
                purchase.completedAt().map(Instant::toString).orElse(null),
                buyer);
    }
}
