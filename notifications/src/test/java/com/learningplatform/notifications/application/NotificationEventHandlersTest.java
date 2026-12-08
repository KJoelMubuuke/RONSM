package com.learningplatform.notifications.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 6.9: what each platform event tells whom. */
class NotificationEventHandlersTest {

    private final NotificationsFixture fx = new NotificationsFixture();

    @Test
    void aCompletedPurchaseIsConfirmedToTheBuyer() { // FR-067
        fx.handlers.onPurchaseCompleted(new PurchaseCompleted(PurchaseId.generate(), fx.student.userId(), fx.guide,
                Money.of(5000, "UGX"), fx.clock.instant()));

        NotificationView confirmation = fx.notifications.inbox(fx.student).getFirst();
        assertEquals(NotificationCategory.PURCHASE_CONFIRMATION, confirmation.category());
        assertTrue(confirmation.body().contains("Maths 2023 solutions"), confirmation.body());
        assertTrue(confirmation.body().contains("UGX 5000"), confirmation.body());
        assertEquals(Optional.of(fx.guide), confirmation.about());
        assertEquals(List.of(), fx.inboxCategories(fx.otherStudent));
    }

    @Test
    void aPasswordChangeIsASecurityAlert() { // SRS 6.9 "account-security events"
        fx.handlers.onPasswordChanged(new PasswordChanged(fx.student.userId(), fx.clock.instant()));

        assertEquals(List.of(NotificationCategory.ACCOUNT_SECURITY), fx.inboxCategories(fx.student));
    }
}
