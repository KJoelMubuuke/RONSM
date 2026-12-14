package com.learningplatform.restapi.commerce;

import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.sharedkernel.Money;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A purchase as the student's receipt and history, and the administrator's transactions, show it (FR-050, FR-067,
 * FR-068). The title is the resource's title now; {@code buyer} is filled for administrators only.
 */
public record PurchaseJson(String id, String type, String resourceId, String title, Price price, String method,
                           String status, String transactionReference, String initiatedAt, String updatedAt,
                           String completedAt, Buyer buyer) {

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
        return new PurchaseJson(
                purchase.id().value().toString(),
                purchase.resource().type().name(),
                purchase.resource().id().toString(),
                catalog.find(purchase.resource()).map(ResourceSummary::title).orElse(null),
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
