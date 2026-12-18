package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.NotFoundException;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;
import java.util.UUID;

/**
 * Paying a purchase with MTN or Airtel Mobile Money through the provider that is switched on (SRS 12.1 steps 5 to 7,
 * A-43). {@code POST /api/mobile-money/charges} starts the charge for the purchase's recorded price and records the
 * provider's reference on the purchase, which is then pending. It answers the provider's page the student opens to
 * confirm, or no page when the PIN prompt goes straight to their phone. The provider sends the student back to Payment
 * Processing, where the platform asks it how the payment ended before granting anything (FR-045).
 * <p>
 * It knows the provider only as a {@link MobileMoneyProvider}, so it works unchanged with any of them. It answers 404
 * while no provider is switched on. Providers need an email for their receipt: the student's contact when it is one,
 * otherwise the first administrator's (A-43).
 */
@RestController
@Transactional
class MobileMoneyCheckout {

    public record Pay(String purchaseId, String phoneNumber, String network) {
    }

    public record Started(String purchaseId, String redirect) {
    }

    private final PurchaseService purchases;
    private final ProfileService profiles;
    private final PaymentProviders providers;
    private final Environment environment;

    MobileMoneyCheckout(PurchaseService purchases, ProfileService profiles, PaymentProviders providers, Environment environment) {
        this.purchases = purchases;
        this.profiles = profiles;
        this.providers = providers;
        this.environment = environment;
    }

    @PostMapping("/api/mobile-money/charges")
    @ResponseStatus(HttpStatus.CREATED)
    Started pay(Actor actor, @RequestBody Pay body) {
        MobileMoneyProvider provider = providers.mobileMoney().orElseThrow(() ->
                new NotFoundException("Mobile money is off: PLATFORM_PAYMENTS_MODE names no Mobile Money provider"));
        PurchaseId id = purchaseId(body.purchaseId());
        PurchaseView purchase = purchases.purchase(actor, id);
        if (purchase.status() != PaymentStatus.INITIATED) {
            throw new ConflictException("This purchase is already being paid, or has ended");
        }
        ProfileView me = profiles.profileOf(actor);
        String reference = provider.newReference(id.value().toString());
        Optional<String> page = provider.start(new MobileMoneyProvider.Charge(reference, purchase.price(),
                emailFor(me), body.phoneNumber(), body.network(), me.displayName().orElse(me.contact()),
                webUrl() + "/commerce/pages/payment-processing/PaymentProcessing.html?purchase=" + id.value()));
        purchases.submitPayment(actor, id, reference);
        return new Started(id.value().toString(), page.orElse(null));
    }

    private String emailFor(ProfileView me) {
        if (me.contact().contains("@")) {
            return me.contact();
        }
        String platform = environment.getProperty("platform.setup.administrator.contact", "");
        if (!platform.contains("@")) {
            throw new IllegalStateException("Mobile money needs an email for the receipt: set PLATFORM_SETUP_ADMINISTRATOR_CONTACT to one");
        }
        return platform;
    }

    private String webUrl() {
        String url = environment.getProperty("platform.web.url", "").strip();
        if (url.isEmpty()) {
            throw new IllegalStateException("Set PLATFORM_WEB_URL, the web app's address, so the payment provider can send the student back");
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static PurchaseId purchaseId(String text) {
        try {
            return new PurchaseId(UUID.fromString(text == null ? "" : text.strip()));
        } catch (IllegalArgumentException malformed) {
            throw new IllegalArgumentException("Field 'purchaseId' is not a valid id: " + text);
        }
    }
}
