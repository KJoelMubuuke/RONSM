package com.learningplatform.notifications.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.commerce.api.PurchaseCompleted;
import com.learningplatform.commerce.api.PurchaseItem;
import com.learningplatform.content.api.ContentCatalog;
import com.learningplatform.content.api.ResourceArchived;
import com.learningplatform.content.api.ResourcePublished;
import com.learningplatform.content.api.ResourceSummary;
import com.learningplatform.entitlements.api.EntitlementQueries;
import com.learningplatform.notifications.application.port.PreferenceRepository;
import com.learningplatform.notifications.domain.NotificationCategory;
import com.learningplatform.notifications.domain.NotificationPreferences;
import com.learningplatform.sharedkernel.UserId;

import java.util.Objects;

/**
 * Turns events from other modules into notifications (SRS 6.9). Bootstrap subscribes each method to its event,
 * so the publishing modules never depend on Notifications.
 */
public final class NotificationEventHandlers {

    private final Notifier notifier;
    private final PreferenceRepository preferences;
    private final ContentCatalog catalog;
    private final EntitlementQueries entitlements;

    public NotificationEventHandlers(Notifier notifier, PreferenceRepository preferences, ContentCatalog catalog,
                                     EntitlementQueries entitlements) {
        this.notifier = Objects.requireNonNull(notifier);
        this.preferences = Objects.requireNonNull(preferences);
        this.catalog = Objects.requireNonNull(catalog);
        this.entitlements = Objects.requireNonNull(entitlements);
    }

    /** Every new user gets default preferences and from then on receives announcements (A-34). */
    public void onUserRegistered(UserRegistered event) {
        if (preferences.find(event.user()).isEmpty()) {
            preferences.save(new NotificationPreferences(event.user()));
        }
    }

    public void onPasswordChanged(PasswordChanged event) {
        notifier.send(event.user(), NotificationCategory.ACCOUNT_SECURITY, "Your password was changed",
                "Your password was changed and you were signed out everywhere. If this was not you, reset it now.", null);
    }

    public void onResourcePublished(ResourcePublished event) {
        for (NotificationPreferences user : preferences.findAll()) {
            notifier.send(user.user(), NotificationCategory.NEW_CONTENT, "New on the platform", event.title(),
                    event.resource());
        }
    }

    public void onResourceArchived(ResourceArchived event) {
        for (UserId holder : entitlements.holdersOf(event.resource())) {
            notifier.send(holder, NotificationCategory.PURCHASED_RESOURCE_CHANGE, "A purchased resource was withdrawn",
                    "\"%s\" is no longer in the catalogue. You can still open it from your library.".formatted(event.title()),
                    event.resource());
        }
    }

    /** FR-067; A-52: a lesson pass says how long it adds, since it starts when a running pass ends. */
    public void onPurchaseCompleted(PurchaseCompleted event) {
        switch (event.item()) {
            case PurchaseItem.ResourceItem bought -> {
                String title = catalog.find(bought.resource()).map(ResourceSummary::title).orElse(bought.resource().toString());
                notifier.send(event.buyer(), NotificationCategory.PURCHASE_CONFIRMATION, "Purchase confirmed",
                        "You bought \"%s\" for %s. It is now in your library.".formatted(title, event.amount()),
                        bought.resource());
            }
            case PurchaseItem.LessonPassItem pass -> notifier.send(event.buyer(),
                    NotificationCategory.PURCHASE_CONFIRMATION, "Lesson pass confirmed",
                    "You bought a %s lesson pass for %s. It adds %d %s of every premium lesson, in every class."
                            .formatted(pass.plan().word(), event.amount(), pass.plan().length().toDays(),
                                    pass.plan().length().toDays() == 1 ? "day" : "days"),
                    null);
        }
    }
}
