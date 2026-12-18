package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mobile Money and cards through JJuma (A-45), as its API documents them at doc.jjuma.com: a payment is created with
 * {@code POST /api/v1/payments/create}, the student pays on JJuma's hosted page, and
 * {@code GET /api/v1/payments/verify/{transaction_id}} says how it ended.
 */
class JjumaGatewayTest {

    private static final String RETURN = "https://ronsm.example/commerce/pages/payment-processing/PaymentProcessing.html?purchase=p-1";
    private static final String CREATED = """
            {"success":true,"status":"success","message":"Payment created successfully",
             "data":{"environment":"test","transaction_id":"TXN-ABC123","reference":"REF-ABC123",
                     "payment_url":"https://pay.jjuma.com/pay/TXN-ABC123","amount":10000,"currency":"UGX",
                     "status":"pending","reused":false}}""";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-18T10:00:00Z"));
    private final List<String> sent = new ArrayList<>();
    private JjumaGateway.Reply next = new JjumaGateway.Reply(200, "{}");

    private final JjumaGateway jjuma = new JjumaGateway((method, path, body) -> {
        sent.add(method + " " + path + (body == null ? "" : " " + body));
        return next;
    }, clock);

    private MobileMoneyProvider.Charge charge() {
        return new MobileMoneyProvider.Charge("JJUMA-p-1-1797588000", Money.of(10_000, "UGX"), "amina@example.com",
                "0771 234-567", "MTN", "Amina N", RETURN);
    }

    private PaymentCheck verified(String status, String amount) {
        next = new JjumaGateway.Reply(200, """
                {"status":"success","data":{"transaction_id":"TXN-ABC123","status":"%s","amount":%s,"currency":"UGX",
                 "reference":"REF-ABC123"}}""".formatted(status, amount));
        return jjuma.check(PaymentMethod.MOBILE_MONEY, "JJUMA-TXN-ABC123").orElseThrow();
    }

    @Test
    void jjumaTakesMobileMoneyAndCards() {
        assertTrue(jjuma instanceof MobileMoneyProvider);
        assertTrue(jjuma instanceof CardProvider);
        assertEquals("JJUMA-", jjuma.prefix());
        assertEquals("JJUMA-p-1-1797588000", jjuma.newReference("p-1"), "a new key for each attempt to pay");
    }

    @Test
    void aMobileMoneyPaymentOpensJjumasPageAndKeepsJjumasTransactionId() {
        next = new JjumaGateway.Reply(200, CREATED);

        PaymentProvider.Opened opened = jjuma.start(charge());

        assertEquals("JJUMA-TXN-ABC123", opened.reference(), "the id JJuma looks payments up by");
        assertEquals(Optional.of("https://pay.jjuma.com/pay/TXN-ABC123"), opened.page());
        String request = sent.getFirst();
        assertTrue(request.startsWith("POST api/v1/payments/create {"), request);
        for (String field : List.of("\"amount\":10000", "\"currency\":\"UGX\"", "\"payment_method\":\"mobile_money\"",
                "\"customer_phone\":\"+256771234567\"", "\"customer_email\":\"amina@example.com\"",
                "\"customer_name\":\"Amina N\"", "\"idempotency_key\":\"JJUMA-p-1-1797588000\"",
                "\"external_order_id\":\"JJUMA-p-1-1797588000\"", "\"redirect_url\":\"" + RETURN + "\"",
                "\"cancel_redirect_url\":\"" + RETURN + "\"")) {
            assertTrue(request.contains(field), field + " in " + request);
        }
    }

    @Test
    void aCardPaymentOpensJjumasPageForCards() {
        next = new JjumaGateway.Reply(200, CREATED);

        PaymentProvider.Opened opened = jjuma.startCheckout(new CardProvider.Checkout("JJUMA-p-1-1797588000",
                Money.of(10_000, "UGX"), "amina@example.com", "Amina N", RETURN));

        assertEquals("JJUMA-TXN-ABC123", opened.reference());
        assertEquals(Optional.of("https://pay.jjuma.com/pay/TXN-ABC123"), opened.page());
        assertTrue(sent.getFirst().contains("\"payment_method\":\"card\""), sent.getFirst());
        assertTrue(!sent.getFirst().contains("customer_phone"), "a card needs no phone number");
    }

    @Test
    void aBadNumberNeverReachesJjuma() {
        var charge = new MobileMoneyProvider.Charge("JJUMA-p-1-1", Money.of(500, "UGX"), "a@b.c", "12345", "MTN", "A", RETURN);
        assertThrows(IllegalArgumentException.class, () -> jjuma.start(charge));
        assertEquals(List.of(), sent);
    }

    @Test
    void aRefusedPaymentSaysWhy() {
        next = new JjumaGateway.Reply(400, """
                {"success":false,"status":"error","message":"Currency is not enabled","code":"INVALID_CURRENCY"}""");
        var refused = assertThrows(IllegalArgumentException.class, () -> jjuma.start(charge()));
        assertTrue(refused.getMessage().contains("Currency is not enabled"), refused.getMessage());
    }

    @Test
    void whenJjumaIsBusyOrDownTheStudentIsAskedToTryAgainLater() {
        for (int status : List.of(429, 500, 503)) {
            next = new JjumaGateway.Reply(status, "{\"success\":false,\"status\":\"error\",\"message\":\"Provider unavailable\"}");
            assertThrows(IllegalStateException.class, () -> jjuma.start(charge()), "HTTP " + status);
        }
    }

    @Test
    void aPaymentIsVerifiedByJjumasTransactionId() {
        PaymentCheck check = verified("successful", "10000");

        assertEquals("GET api/v1/payments/verify/TXN-ABC123", sent.getFirst());
        assertEquals(Outcome.SUCCEEDED, check.outcome());
        assertEquals(Money.of(10_000, "UGX"), check.amount(), "the platform compares it with the recorded price");
    }

    @Test
    void onlySuccessfulIsPaid() {
        assertEquals(Outcome.FAILED, verified("failed", "10000").outcome());
        assertEquals(Outcome.CANCELLED, verified("cancelled", "10000").outcome());
        assertEquals(Outcome.FAILED, verified("refunded", "10000").outcome(), "the money went back");
        assertEquals(Outcome.FAILED, verified("reversed", "10000").outcome(), "the money went back");
        assertEquals(Outcome.PENDING, verified("pending", "10000").outcome());
        assertEquals(Outcome.PENDING, verified("flagged", "10000").outcome(), "held for review by JJuma");
        assertEquals(Outcome.PENDING, verified("something_new", "10000").outcome(), "an unknown status is not paid");
    }

    @Test
    void aPaymentJjumaDoesNotKnowWasNeverMade() {
        next = new JjumaGateway.Reply(404, "{\"detail\":\"Transaction not found\"}");
        assertEquals(Optional.empty(), jjuma.check(PaymentMethod.CARD, "JJUMA-TXN-GONE"));
    }

    @Test
    void anOutageNeverFailsAPayment() {
        next = new JjumaGateway.Reply(503, "Service Unavailable");
        assertEquals(Outcome.PENDING, jjuma.check(PaymentMethod.MOBILE_MONEY, "JJUMA-TXN-ABC123").orElseThrow().outcome());
    }
}
