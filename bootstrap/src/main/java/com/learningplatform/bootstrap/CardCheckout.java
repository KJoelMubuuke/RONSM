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

/**
 * Paying a purchase with a Visa or Mastercard card through the provider that is switched on (SRS 12.1 steps 5 to 7,
 * A-44). {@code POST /api/card/checkouts} opens the provider's card page for the purchase's recorded price, records the
 * provider's reference on the purchase, which is then pending, and answers the page's address. The student types their
 * card details there, never on the platform's pages. The provider sends them back to Payment Processing, where the
 * platform asks it how the payment ended before granting anything (FR-045).
 * <p>
 * It knows the provider only as a {@link CardProvider}. It answers 404 while the provider switched on takes no cards,
 * and pays only purchases made for cards.
 */
@RestController
@Transactional
class CardCheckout {

    public record Pay(String purchaseId) {
    }

    public record Started(String purchaseId, String redirect) {
    }

    private final PurchaseService purchases;
    private final ProfileService profiles;
    private final PaymentProviders providers;
    private final Environment environment;

    CardCheckout(PurchaseService purchases, ProfileService profiles, PaymentProviders providers, Environment environment) {
        this.purchases = purchases;
        this.profiles = profiles;
        this.providers = providers;
        this.environment = environment;
    }

    @PostMapping("/api/card/checkouts")
    @ResponseStatus(HttpStatus.CREATED)
    Started pay(Actor actor, @RequestBody Pay body) {
        CardProvider provider = providers.card().orElseThrow(() ->
                new NotFoundException("Card payments are off: the payment provider switched on takes no cards"));
        PurchaseView purchase = Checkouts.payable(purchases, actor, body.purchaseId(), PaymentMethod.CARD);
        ProfileView me = profiles.profileOf(actor);
        String reference = provider.newReference(purchase.id().value().toString());
        PaymentProvider.Opened opened = provider.startCheckout(new CardProvider.Checkout(reference, purchase.price(),
                Checkouts.emailFor(me, environment), Checkouts.nameOf(me), Checkouts.returnUrl(environment, purchase.id())));
        purchases.submitPayment(actor, purchase.id(), opened.reference());
        return new Started(purchase.id().value().toString(), opened.page().orElseThrow(() ->
                new IllegalStateException("The card provider opened no page for the payment")));
    }
}
