package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import org.springframework.core.env.Environment;

import java.util.UUID;

/**
 * What the Mobile Money and card checkouts share (SRS 12.1, A-43, A-44): the purchase to pay, the email and name for
 * the provider's receipt, and the page the provider sends the student back to.
 */
final class Checkouts {

    private Checkouts() {
    }

    /** The student's purchase, if it was made for this way to pay and has not started paying yet. */
    static PurchaseView payable(PurchaseService purchases, Actor actor, String purchaseId, PaymentMethod method) {
        PurchaseView purchase = purchases.purchase(actor, purchaseId(purchaseId));
        if (purchase.method() != method) {
            throw new IllegalArgumentException("This purchase was made for " + purchase.method() + ", not " + method);
        }
        if (purchase.status() != PaymentStatus.INITIATED) {
            throw new ConflictException("This purchase is already being paid, or has ended");
        }
        return purchase;
    }

    /** Providers need an email for their receipt: the student's contact when it is one, otherwise the first administrator's. */
    static String emailFor(ProfileView me, Environment environment) {
        if (me.contact().contains("@")) {
            return me.contact();
        }
        String platform = environment.getProperty("platform.setup.administrator.contact", "");
        if (!platform.contains("@")) {
            throw new IllegalStateException("Payments need an email for the receipt: set PLATFORM_SETUP_ADMINISTRATOR_CONTACT to one");
        }
        return platform;
    }

    static String nameOf(ProfileView me) {
        return me.displayName().orElse(me.contact());
    }

    /** Payment Processing for this purchase, where the provider sends the student back (SRS 12.2). */
    static String returnUrl(Environment environment, PurchaseId id) {
        String url = environment.getProperty("platform.web.url", "").strip();
        if (url.isEmpty()) {
            throw new IllegalStateException("Set PLATFORM_WEB_URL, the web app's address, so the payment provider can send the student back");
        }
        String site = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        return site + "/commerce/pages/payment-processing/PaymentProcessing.html?purchase=" + id.value();
    }

    private static PurchaseId purchaseId(String text) {
        try {
            return new PurchaseId(UUID.fromString(text == null ? "" : text.strip()));
        } catch (IllegalArgumentException malformed) {
            throw new IllegalArgumentException("Field 'purchaseId' is not a valid id: " + text);
        }
    }
}
