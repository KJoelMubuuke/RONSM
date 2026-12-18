package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.PremiumGuideId;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.application.NewPremiumGuide;
import com.learningplatform.content.application.NewQuestionPaper;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Money;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.ResourceRef;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.learningplatform.bootstrap.TestPlatform.pdf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A student pays for a premium guide with a Visa or Mastercard card (A-44). They type their card details on the
 * provider's own secure page, so the platform never sees a card number; the guide is theirs only once the provider
 * says the payment succeeded (FR-045). Any {@link CardProvider} can take the checkout.
 */
class CardCheckoutTest {

    private static final Money PRICE = Money.of(5000, "UGX");

    private final TestPlatform fx = new TestPlatform();
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("platform.web.url", "https://ronsm.example")
            .withProperty("platform.setup.administrator.contact", "admin@school.ug");
    private final List<CardProvider.Checkout> checkouts = new ArrayList<>();
    private Outcome outcome = Outcome.PENDING;
    private String ownId; // A-45: some providers name the payment themselves
    private final List<String> checked = new ArrayList<>();
    private final ResourceRef guide;

    /** A card provider the platform has never heard of. */
    private final CardProvider cards = new CardProvider() {
        @Override
        public String prefix() {
            return "CARDS-";
        }

        @Override
        public String newReference(String purchaseId) {
            return "CARDS-" + purchaseId;
        }

        @Override
        public Opened startCheckout(Checkout checkout) {
            checkouts.add(checkout);
            return new Opened(ownId == null ? checkout.reference() : ownId,
                    Optional.of("https://pay.example/card/" + checkout.reference()));
        }

        @Override
        public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
            checked.add(reference);
            return Optional.of(new PaymentCheck(outcome, PRICE));
        }
    };

    CardCheckoutTest() {
        QuestionPaperId paper = fx.platform.authoring().uploadQuestionPaper(fx.admin, new NewQuestionPaper(
                fx.details("UNEB Physics 2023 Paper 1", "S6", "Physics"), ExaminationType.PAST_PAPER,
                Year.of(2023), pdf("papers/p1.pdf")));
        fx.platform.publication().submitForReview(fx.admin, paper.toRef());
        fx.approveAndPublish(paper.toRef());
        PremiumGuideId guideId = fx.platform.authoring().createPremiumGuide(fx.creator, new NewPremiumGuide(
                fx.details("Worked solutions: Physics 2023 Paper 1", "S6", "Physics"), paper,
                pdf("guides/p1.pdf"), pdf("guides/p1-preview.pdf")));
        guide = guideId.toRef();
        fx.platform.publication().submitForReview(fx.creator, guide);
        fx.platform.publication().setPrice(fx.admin, guide, PRICE);
        fx.approveAndPublish(guide);
    }

    private CardCheckout checkout() {
        return new CardCheckout(fx.platform.purchases(), fx.platform.profiles(), fx.platform.paymentProviders(), environment);
    }

    private PurchaseId bought(PaymentMethod method) {
        return fx.platform.purchases().initiatePurchase(fx.student, guide, method);
    }

    @Test
    void theStudentPaysOnTheProvidersCardPageAndTheGuideIsTheirsOnceItConfirms() {
        fx.platform.paymentProviders().use(cards);
        PurchaseId id = bought(PaymentMethod.CARD);

        CardCheckout.Started started = checkout().pay(fx.student, new CardCheckout.Pay(id.value().toString()));

        assertEquals("https://pay.example/card/CARDS-" + id.value(), started.redirect());
        CardProvider.Checkout sent = checkouts.getFirst();
        assertEquals(PRICE, sent.amount(), "the price recorded when the purchase began");
        assertEquals("admin@school.ug", sent.email(), "the student has no email, so receipts go to the platform");
        assertEquals("https://ronsm.example/commerce/pages/payment-processing/PaymentProcessing.html?purchase=" + id.value(),
                sent.returnUrl());
        assertEquals(PaymentStatus.PENDING, fx.platform.purchases().purchase(fx.student, id).status());

        outcome = Outcome.SUCCEEDED;
        assertEquals(PaymentStatus.COMPLETED, fx.platform.purchases().refreshStatus(fx.student, id).status());
    }

    @Test
    void aProviderThatNamesThePaymentItselfIsAskedAboutItByThatName() { // A-45
        fx.platform.paymentProviders().use(cards);
        PurchaseId id = bought(PaymentMethod.CARD);
        ownId = "CARDS-TXN-77";

        checkout().pay(fx.student, new CardCheckout.Pay(id.value().toString()));

        assertEquals(Optional.of("CARDS-TXN-77"), fx.platform.purchases().purchase(fx.student, id).transactionReference());
        outcome = Outcome.SUCCEEDED;
        assertEquals(PaymentStatus.COMPLETED, fx.platform.purchases().refreshStatus(fx.student, id).status());
        assertEquals("CARDS-TXN-77", checked.getLast());
    }

    @Test
    void aPaymentAlreadyUnderWayIsNotStartedTwice() {
        fx.platform.paymentProviders().use(cards);
        PurchaseId id = bought(PaymentMethod.CARD);
        CardCheckout checkout = checkout();
        checkout.pay(fx.student, new CardCheckout.Pay(id.value().toString()));

        assertThrows(ConflictException.class, () -> checkout.pay(fx.student, new CardCheckout.Pay(id.value().toString())));
    }

    @Test
    void aPurchaseMadeForMobileMoneyIsNotPaidByCard() {
        fx.platform.paymentProviders().use(cards);
        PurchaseId id = bought(PaymentMethod.MOBILE_MONEY);

        assertThrows(IllegalArgumentException.class, () -> checkout().pay(fx.student, new CardCheckout.Pay(id.value().toString())));
    }

    @Test
    void withoutACardProviderThereIsNoCardCheckout() {
        PurchaseId id = bought(PaymentMethod.CARD);

        assertThrows(NotFoundException.class, () -> checkout().pay(fx.student, new CardCheckout.Pay(id.value().toString())));
    }
}
