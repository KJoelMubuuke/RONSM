package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.api.PurchaseId;
import com.learningplatform.commerce.domain.PaymentStatus;
import com.learningplatform.content.api.ExaminationType;
import com.learningplatform.content.api.PremiumGuideId;
import com.learningplatform.content.api.QuestionPaperId;
import com.learningplatform.content.application.NewPremiumGuide;
import com.learningplatform.content.application.NewQuestionPaper;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.infrastructure.FakePaymentGateway;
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
import java.util.Set;

import static com.learningplatform.bootstrap.TestPlatform.pdf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A student pays for a premium guide with MTN Mobile Money through Flutterwave (SRS 12.1, A-43). */
class MobileMoneyCheckoutTest {

    private static final Money PRICE = Money.of(5000, "UGX");

    private final TestPlatform fx = new TestPlatform();
    private final List<String> sent = new ArrayList<>();
    private String verifyAnswer = "{\"status\":\"success\",\"data\":{\"status\":\"pending\",\"amount\":5000,\"currency\":\"UGX\"}}";
    private final FlutterwaveGateway flutterwave = new FlutterwaveGateway((method, path, body) -> {
        sent.add(method + " " + path + (body == null ? "" : " " + body));
        return method.equals("POST")
                ? new FlutterwaveGateway.Reply(200, "{\"status\":\"success\",\"meta\":{\"authorization\":{\"mode\":\"redirect\",\"redirect\":\"https://checkout.example/1\"}}}")
                : new FlutterwaveGateway.Reply(200, verifyAnswer);
    }, fx.clock);
    private final MockEnvironment environment = new MockEnvironment()
            .withProperty("platform.web.url", "https://ronsm.example/")
            .withProperty("platform.setup.administrator.contact", "admin@school.ug");
    private final ResourceRef guide;

    MobileMoneyCheckoutTest() {
        QuestionPaperId paper = fx.platform.authoring().uploadQuestionPaper(fx.admin, new NewQuestionPaper(
                fx.details("UNEB Mathematics 2023 Paper 1", "S6", "Mathematics"), ExaminationType.PAST_PAPER,
                Year.of(2023), pdf("papers/p1.pdf")));
        fx.platform.publication().submitForReview(fx.admin, paper.toRef());
        fx.approveAndPublish(paper.toRef());
        PremiumGuideId guideId = fx.platform.authoring().createPremiumGuide(fx.creator, new NewPremiumGuide(
                fx.details("Worked solutions: Mathematics 2023 Paper 1", "S6", "Mathematics"), paper,
                pdf("guides/p1.pdf"), pdf("guides/p1-preview.pdf")));
        guide = guideId.toRef();
        fx.platform.publication().submitForReview(fx.creator, guide);
        fx.platform.publication().setPrice(fx.admin, guide, PRICE);
        fx.approveAndPublish(guide);
    }

    private MobileMoneyCheckout checkout(PaymentProviders providers) {
        return new MobileMoneyCheckout(fx.platform.purchases(), fx.platform.profiles(), providers, environment);
    }

    private MobileMoneyCheckout checkout() {
        fx.platform.paymentProviders().use(flutterwave);
        return checkout(fx.platform.paymentProviders());
    }

    @Test
    void theStudentPaysWithMtnAndTheGuideIsTheirsOnceFlutterwaveConfirms() {
        PurchaseId id = fx.platform.purchases().initiatePurchase(fx.student, guide, PaymentMethod.MOBILE_MONEY);

        MobileMoneyCheckout.Started started = checkout().pay(fx.student,
                new MobileMoneyCheckout.Pay(id.value().toString(), "0771234567", "MTN"));

        assertEquals("https://checkout.example/1", started.redirect());
        String charge = sent.getFirst();
        assertTrue(charge.contains("\"amount\":5000") && charge.contains("\"phone_number\":\"256771234567\""), charge);
        assertTrue(charge.contains("\"email\":\"admin@school.ug\""), "the student has no email, so receipts go to the platform: " + charge);
        assertTrue(charge.contains("https://ronsm.example/commerce/pages/payment-processing/PaymentProcessing.html?purchase=" + id.value()), charge);
        assertEquals(PaymentStatus.PENDING, fx.platform.purchases().purchase(fx.student, id).status());

        verifyAnswer = "{\"status\":\"success\",\"data\":{\"status\":\"successful\",\"amount\":5000,\"currency\":\"UGX\"}}";
        assertEquals(PaymentStatus.COMPLETED, fx.platform.purchases().refreshStatus(fx.student, id).status());
    }

    @Test
    void aPaymentAlreadyUnderWayIsNotChargedTwice() {
        PurchaseId id = fx.platform.purchases().initiatePurchase(fx.student, guide, PaymentMethod.MOBILE_MONEY);
        MobileMoneyCheckout checkout = checkout();
        checkout.pay(fx.student, new MobileMoneyCheckout.Pay(id.value().toString(), "0771234567", "MTN"));

        assertThrows(ConflictException.class,
                () -> checkout.pay(fx.student, new MobileMoneyCheckout.Pay(id.value().toString(), "0771234567", "MTN")));
    }

    @Test
    void withoutAProviderThereIsNoMobileMoneyCheckout() {
        PurchaseId id = fx.platform.purchases().initiatePurchase(fx.student, guide, PaymentMethod.MOBILE_MONEY);
        MobileMoneyCheckout off = checkout(new PaymentProviders(new FakePaymentGateway(), Set.of()));

        assertThrows(NotFoundException.class,
                () -> off.pay(fx.student, new MobileMoneyCheckout.Pay(id.value().toString(), "0771234567", "MTN")));
    }

    @Test
    void paymentsStartedWithFlutterwaveAreAskedOfFlutterwaveAndTestOnesOfTheTestProvider() {
        PaymentProviders providers = new PaymentProviders(new FakePaymentGateway(), Set.of(FlutterwaveGateway.PREFIX));
        assertEquals(PaymentStatus.PENDING.name(), providers.check(PaymentMethod.MOBILE_MONEY, "FLW-x-1").orElseThrow().outcome().name(),
                "a Flutterwave payment stays pending while Flutterwave is switched off: real money is never failed by a setting");
        providers.use(flutterwave);
        providers.check(PaymentMethod.MOBILE_MONEY, "FLW-x-1");
        assertTrue(sent.getLast().contains("tx_ref=FLW-x-1"));
    }

    @Test
    void anyProviderCanTakeTheCheckout() { // open/closed: the checkout knows the interface, not Flutterwave
        List<MobileMoneyProvider.Charge> charges = new ArrayList<>();
        fx.platform.paymentProviders().use(new MobileMoneyProvider() {
            @Override
            public String prefix() {
                return "ACME-";
            }

            @Override
            public String newReference(String purchaseId) {
                return "ACME-" + purchaseId;
            }

            @Override
            public Opened start(Charge charge) {
                charges.add(charge);
                return new Opened(charge.reference(), Optional.empty());
            }

            @Override
            public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
                return Optional.of(new PaymentCheck(PaymentCheck.Outcome.PENDING, PRICE));
            }
        });
        PurchaseId id = fx.platform.purchases().initiatePurchase(fx.student, guide, PaymentMethod.MOBILE_MONEY);

        MobileMoneyCheckout.Started started = checkout(fx.platform.paymentProviders()).pay(fx.student,
                new MobileMoneyCheckout.Pay(id.value().toString(), "0701234567", "AIRTEL"));

        assertNull(started.redirect(), "the PIN prompt went straight to the phone");
        assertEquals("ACME-" + id.value(), charges.getFirst().reference());
        assertEquals(PRICE, charges.getFirst().amount());
        assertEquals("AIRTEL", charges.getFirst().network());
        assertEquals(PaymentStatus.PENDING, fx.platform.purchases().purchase(fx.student, id).status());
    }

    @Test
    void aPurchaseMadeForCardIsNotPaidByMobileMoney() {
        PurchaseId id = fx.platform.purchases().initiatePurchase(fx.student, guide, PaymentMethod.CARD);

        assertThrows(IllegalArgumentException.class,
                () -> checkout().pay(fx.student, new MobileMoneyCheckout.Pay(id.value().toString(), "0771234567", "MTN")));
    }
}
