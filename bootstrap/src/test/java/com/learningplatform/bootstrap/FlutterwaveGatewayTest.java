package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.sharedkernel.Money;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mobile money through Flutterwave (A-43): starting a Uganda charge and asking how it ended, as its v3 API does. */
class FlutterwaveGatewayTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-16T10:00:00Z"));
    private final List<String> sent = new ArrayList<>();
    private FlutterwaveGateway.Reply next = new FlutterwaveGateway.Reply(200, "{}");

    private final FlutterwaveGateway flutterwave = new FlutterwaveGateway((method, path, body) -> {
        sent.add(method + " " + path + (body == null ? "" : " " + body));
        return next;
    }, clock);

    private MobileMoneyProvider.Charge charge(String reference) {
        return new MobileMoneyProvider.Charge(reference, Money.of(10_000, "UGX"), "amina@example.com", "0771 234-567",
                "mtn", "Amina N", "https://ronsm.example/commerce/pages/payment-processing/PaymentProcessing.html?purchase=p-1");
    }

    @Test
    void aReferenceNamesThePurchaseAndWhenItStarted() {
        assertEquals("FLW-p-1-1797415200", flutterwave.newReference("p-1"));
    }

    @Test
    void aChargeGoesToUgandaMobileMoneyAndGivesTheStudentFlutterwavesPage() {
        next = new FlutterwaveGateway.Reply(200, """
                {"status":"success","message":"Charge initiated",
                 "meta":{"authorization":{"redirect":"https://checkout.example/verify/1","mode":"redirect"}}}""");

        PaymentProvider.Opened opened = flutterwave.start(charge("FLW-p-1-1797415200"));

        assertEquals(Optional.of("https://checkout.example/verify/1"), opened.page());
        assertEquals("FLW-p-1-1797415200", opened.reference(), "Flutterwave keeps the reference it was given");
        String request = sent.getFirst();
        assertTrue(request.startsWith("POST v3/charges?type=mobile_money_uganda {"), request);
        for (String field : List.of("\"tx_ref\":\"FLW-p-1-1797415200\"", "\"amount\":10000", "\"currency\":\"UGX\"",
                "\"phone_number\":\"256771234567\"", "\"network\":\"MTN\"", "\"email\":\"amina@example.com\"")) {
            assertTrue(request.contains(field), field + " in " + request);
        }
    }

    @Test
    void aChargeWithoutAPageMeansThePromptGoesStraightToThePhone() {
        next = new FlutterwaveGateway.Reply(200, "{\"status\":\"success\",\"message\":\"Charge initiated\",\"data\":{}}");
        assertEquals(Optional.empty(), flutterwave.start(charge("FLW-p-1-1797415200")).page());
    }

    @Test
    void aRefusedChargeSaysWhy() {
        next = new FlutterwaveGateway.Reply(400, "{\"status\":\"error\",\"message\":\"Invalid phone number\"}");
        var refused = assertThrows(IllegalArgumentException.class, () -> flutterwave.start(charge("FLW-p-1-1797415200")));
        assertTrue(refused.getMessage().contains("Invalid phone number"), refused.getMessage());
    }

    @Test
    void onlyUgandanNumbersOnMtnOrAirtelAreAccepted() {
        assertEquals("256701234567", FlutterwaveGateway.ugandanNumber("+256 70 123 4567"));
        assertEquals("256751234567", FlutterwaveGateway.ugandanNumber("751234567"));
        assertThrows(IllegalArgumentException.class, () -> FlutterwaveGateway.ugandanNumber("12345"));
        var charge = new MobileMoneyProvider.Charge("FLW-p-1-1", Money.of(500, "UGX"), "a@b.c", "0771234567", "VODAFONE", "A", "https://x");
        assertThrows(IllegalArgumentException.class, () -> flutterwave.start(charge));
    }

    @Test
    void aSuccessfulTransactionCountsWithTheAmountFlutterwaveReceived() {
        next = new FlutterwaveGateway.Reply(200, """
                {"status":"success","data":{"tx_ref":"FLW-p-1-1797415200","status":"successful","amount":10000,"currency":"UGX"}}""");

        Optional<PaymentCheck> check = flutterwave.check(PaymentMethod.MOBILE_MONEY, "FLW-p-1-1797415200");

        assertEquals(Optional.of(new PaymentCheck(Outcome.SUCCEEDED, Money.of(10_000, "UGX"))), check);
        assertEquals("GET v3/transactions/verify_by_reference?tx_ref=FLW-p-1-1797415200", sent.getFirst());
    }

    @Test
    void failedAndUnfinishedTransactionsAreSaidSo() {
        next = new FlutterwaveGateway.Reply(200, "{\"status\":\"success\",\"data\":{\"status\":\"failed\",\"amount\":10000,\"currency\":\"UGX\"}}");
        assertEquals(Outcome.FAILED, flutterwave.check(PaymentMethod.MOBILE_MONEY, "FLW-p-1-1797415200").orElseThrow().outcome());
        next = new FlutterwaveGateway.Reply(200, "{\"status\":\"success\",\"data\":{\"status\":\"pending\",\"amount\":10000,\"currency\":\"UGX\"}}");
        assertEquals(Outcome.PENDING, flutterwave.check(PaymentMethod.MOBILE_MONEY, "FLW-p-1-1797415200").orElseThrow().outcome());
    }

    @Test
    void anUnknownTransactionWaitsHalfAnHourBeforeItCountsAsNeverMade() {
        String reference = flutterwave.newReference("p-1");
        next = new FlutterwaveGateway.Reply(400, "{\"status\":\"error\",\"message\":\"No transaction was found for this id\"}");

        clock.advance(Duration.ofMinutes(29));
        assertEquals(Outcome.PENDING, flutterwave.check(PaymentMethod.MOBILE_MONEY, reference).orElseThrow().outcome());
        clock.advance(Duration.ofMinutes(2));
        assertEquals(Optional.empty(), flutterwave.check(PaymentMethod.MOBILE_MONEY, reference));
    }

    @Test
    void anOutageNeverFailsAPayment() {
        next = new FlutterwaveGateway.Reply(503, "Service Unavailable");
        assertEquals(Outcome.PENDING, flutterwave.check(PaymentMethod.MOBILE_MONEY, "FLW-p-1-1797415200").orElseThrow().outcome());
    }
}
