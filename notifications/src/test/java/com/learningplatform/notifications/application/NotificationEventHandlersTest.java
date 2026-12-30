package com.learningplatform.notifications.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.commerce.api.LessonPassPlan;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.api.PurchaseItem;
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
        fx.handlers.onPurchaseCompleted(new PurchaseCompleted(PurchaseId.generate(), fx.student.userId(), PurchaseItem.of(fx.guide),
                Money.of(5000, "UGX"), fx.clock.instant()));

        NotificationView confirmation = fx.notifications.inbox(fx.student).getFirst();
        assertEquals(NotificationCategory.PURCHASE_CONFIRMATION, confirmation.category());
        assertTrue(confirmation.body().contains("Maths 2023 solutions"), confirmation.body());
        assertTrue(confirmation.body().contains("UGX 5000"), confirmation.body());
        assertEquals(Optional.of(fx.guide), confirmation.about());
        assertEquals(List.of(), fx.inboxCategories(fx.otherStudent));
    }

    @Test
    void aPaidLessonPassIsConfirmedToTheBuyer() { // FR-067, A-52
        fx.handlers.onPurchaseCompleted(new PurchaseCompleted(PurchaseId.generate(), fx.student.userId(),
                PurchaseItem.of(LessonPassPlan.WEEKLY), Money.of(8000, "UGX"), fx.clock.instant()));

        NotificationView confirmation = fx.notifications.inbox(fx.student).getFirst();
        assertEquals(NotificationCategory.PURCHASE_CONFIRMATION, confirmation.category());
        assertTrue(confirmation.body().contains("weekly lesson pass"), confirmation.body());
        assertTrue(confirmation.body().contains("UGX 8000"), confirmation.body());
        assertTrue(confirmation.body().contains("7 days"), confirmation.body());
        assertEquals(Optional.empty(), confirmation.about());
    }

    @Test
    void aPasswordChangeIsASecurityAlert() { // SRS 6.9 "account-security events"
        fx.handlers.onPasswordChanged(new PasswordChanged(fx.student.userId(), fx.clock.instant()));

        assertEquals(List.of(NotificationCategory.ACCOUNT_SECURITY), fx.inboxCategories(fx.student));
    }

    @Test
    void newContentIsAnnouncedOnlyToUsersWhoAskedForIt() { // SRS 6.9, A-33: promotional alerts are opt-in
        fx.notifications.setNewContentAlerts(fx.student, true);

        fx.handlers.onResourcePublished(new ResourcePublished(fx.guide, "Maths 2023 solutions", fx.clock.instant()));

        assertEquals(List.of(NotificationCategory.NEW_CONTENT), fx.inboxCategories(fx.student));
        assertEquals(List.of(), fx.inboxCategories(fx.otherStudent));
    }

    @Test
    void withdrawingAResourceTellsThoseWhoBoughtIt() { // SRS 6.9 "changes to purchased-resource availability"
        fx.entitlements.grantForPurchase(fx.student.userId(), fx.guide, "purchase:1");

        fx.handlers.onResourceArchived(new ResourceArchived(fx.guide, "Maths 2023 solutions", fx.clock.instant()));

        assertEquals(List.of(NotificationCategory.PURCHASED_RESOURCE_CHANGE), fx.inboxCategories(fx.student));
        assertEquals(List.of(), fx.inboxCategories(fx.otherStudent));
    }

    @Test
    void notificationsArePushedToTheDevice() { // SRS 9.3 push notification service
        fx.handlers.onPasswordChanged(new PasswordChanged(fx.student.userId(), fx.clock.instant()));

        assertEquals(1, fx.push.sent().size());
        assertEquals(fx.student.userId(), fx.push.sent().getFirst().recipient());
    }
}
