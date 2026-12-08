package com.learningplatform.commerce.application;

import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.domain.PaymentMethod;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.AccessLevel;
import com.learningplatform.content.api.PublicationStatus;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import com.learningplatform.sharedkernel.ResourceType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.learningplatform.commerce.application.CommerceFixture.PRICE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseServiceTest {

    private final CommerceFixture fx = new CommerceFixture();
    private final PurchaseService purchases = fx.purchases;

    private long completedEvents() {
        return fx.events.stream().filter(PurchaseCompleted.class::isInstance).count();
    }

    @Nested
    class StartingAPurchase {

        @Test
        void aStudentStartsAPurchaseAtTheDisplayedPrice() { // FR-044, FR-064
            PurchaseId id = fx.start(fx.student, fx.guide);

            PurchaseView purchase = purchases.purchase(fx.student, id);
            assertEquals(PaymentStatus.INITIATED, purchase.status());
            assertEquals(PRICE, purchase.price());
            assertEquals(fx.guide, purchase.resource());
            assertEquals(PaymentMethod.MOBILE_MONEY, purchase.method());
        }

        @Test
        void startingAPurchaseNeverGrantsAccessByItself() { // SRS 7.2
            fx.start(fx.student, fx.guide);

            assertFalse(fx.entitlements.hasAccess(fx.student.userId(), fx.guide));
        }

        @Test
        void onlyStudentsBuyResources() { // SRS 4.1
            assertThrows(AccessDeniedException.class,
                    () -> purchases.initiatePurchase(fx.creator, fx.guide, PaymentMethod.GOOGLE_PLAY));
        }

        @Test
        void unknownOrUnpublishedResourcesCannotBeBought() {
            ResourceRef unknown = new ResourceRef(ResourceType.PREMIUM_GUIDE, UUID.randomUUID());
            ResourceRef draft = fx.catalog.add(PublicationStatus.DRAFT, AccessLevel.PREMIUM, PRICE);
            ResourceRef archived = fx.catalog.add(PublicationStatus.ARCHIVED, AccessLevel.PREMIUM, PRICE);

            assertThrows(NotFoundException.class, () -> fx.start(fx.student, unknown));
            assertThrows(NotFoundException.class, () -> fx.start(fx.student, draft));
            assertThrows(NotFoundException.class, () -> fx.start(fx.student, archived));
        }

        @Test
        void freeResourcesAreNotSold() { // SRS 6.4: free papers stay free
            ResourceRef free = fx.catalog.add(PublicationStatus.PUBLISHED, AccessLevel.FREE, null);

            assertThrows(IllegalStateException.class, () -> fx.start(fx.student, free));
        }

        @Test
        void aResourceTheStudentAlreadyOwnsIsNotSoldAgain() { // prevents duplicate charges
            fx.buy(fx.student, fx.guide);

            assertThrows(ConflictException.class, () -> fx.start(fx.student, fx.guide));
        }

        @Test
        void aLaterPriceChangeDoesNotChangeAStartedPurchase() { // FR-049
            PurchaseId id = fx.start(fx.student, fx.guide);

            fx.catalog.changePrice(fx.guide, Money.of(8000, "UGX"));

            assertEquals(PRICE, purchases.purchase(fx.student, id).price());
        }
    }
}
