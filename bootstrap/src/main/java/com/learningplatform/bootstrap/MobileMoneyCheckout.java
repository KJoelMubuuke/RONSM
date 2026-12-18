package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.ProfileService;
import com.learningplatform.accounts.application.ProfileView;
import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.PurchaseService;
import com.learningplatform.commerce.application.PurchaseView;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Paying a purchase with MTN or Airtel Mobile Money through the provider that is switched on (SRS 12.1 steps 5 to 7,
 * A-43). {@code POST /api/mobile-money/charges} starts the charge for the purchase's recorded price and records the
 * provider's reference on the purchase, which is then pending. It answers the provider's page the student opens to
 * confirm, or no page when the PIN prompt goes straight to their phone. The provider sends the student back to Payment
 * Processing, where the platform asks it how the payment ended before granting anything (FR-045).
 * <p>
 * It knows the provider only as a {@link MobileMoneyProvider}, so it works unchanged with any of them. It answers 404
 * while no Mobile Money provider is switched on, and pays only purchases made for Mobile Money.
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
        PurchaseView purchase = Checkouts.payable(purchases, actor, body.purchaseId(), PaymentMethod.MOBILE_MONEY);
        ProfileView me = profiles.profileOf(actor);
        String reference = provider.newReference(purchase.id().value().toString());
        Optional<String> page = provider.start(new MobileMoneyProvider.Charge(reference, purchase.price(),
                Checkouts.emailFor(me, environment), body.phoneNumber(), body.network(), Checkouts.nameOf(me),
                Checkouts.returnUrl(environment, purchase.id())));
        purchases.submitPayment(actor, purchase.id(), reference);
        return new Started(purchase.id().value().toString(), page.orElse(null));
    }
}
