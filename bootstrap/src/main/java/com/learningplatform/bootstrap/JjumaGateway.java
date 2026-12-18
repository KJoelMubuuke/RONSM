package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.sharedkernel.Money;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Mobile Money and cards through JJuma (A-45), as documented at doc.jjuma.com. Both open a payment with
 * {@code POST /api/v1/payments/create} and send the student to JJuma's hosted page ({@code payment_url}), where they
 * finish paying; JJuma then sends them back to Payment Processing. {@link #check} asks
 * {@code GET /api/v1/payments/verify/{transaction_id}} how it ended, and only {@code successful} grants a guide (FR-045).
 * <p>
 * JJuma looks payments up by its own {@code transaction_id}, so that, with {@value #PREFIX} in front, is the reference
 * the purchase keeps. The reference made before the payment exists is sent as the idempotency key, so the same attempt
 * is never charged twice. Test and live keys use the same address; the key decides which.
 */
final class JjumaGateway implements MobileMoneyProvider, CardProvider {

    static final String PREFIX = "JJUMA-";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** One call to JJuma: {@code path} is relative to https://api.jjuma.com/, {@code body} JSON or null. */
    interface Transport {
        Reply send(String method, String path, String body);
    }

    record Reply(int status, String body) {
    }

    private final Transport transport;
    private final Clock clock;

    JjumaGateway(Transport transport, Clock clock) {
        this.transport = Objects.requireNonNull(transport);
        this.clock = Objects.requireNonNull(clock);
    }

    /** JJuma's servers, with the secret key (bp_test_sec_… in test mode, bp_live_sec_… live). */
    static JjumaGateway connect(String secretKey, Clock clock) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return new JjumaGateway((method, path, body) -> {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("https://api.jjuma.com/" + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + secretKey)
                    .header("Accept", "application/json");
            if (body != null) {
                request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
            } else {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            }
            try {
                HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
                return new Reply(response.statusCode(), response.body());
            } catch (IOException unreachable) {
                return new Reply(503, unreachable.getMessage());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return new Reply(503, "interrupted");
            }
        }, clock);
    }

    @Override
    public String prefix() {
        return PREFIX;
    }

    /** A key for one attempt to pay a purchase: the purchase and the second the attempt began. */
    @Override
    public String newReference(String purchaseId) {
        return PREFIX + purchaseId + "-" + clock.instant().getEpochSecond();
    }

    /** The student's number is filled in on JJuma's page; JJuma asks the network itself. */
    @Override
    public Opened start(Charge charge) {
        Map<String, Object> body = payment(charge.reference(), charge.amount(), "mobile_money", charge.email(),
                charge.fullName(), charge.returnUrl());
        body.put("customer_phone", "+" + UgandanNumbers.international(charge.phoneNumber()));
        return create(body);
    }

    @Override
    public Opened startCheckout(Checkout checkout) {
        return create(payment(checkout.reference(), checkout.amount(), "card", checkout.email(), checkout.fullName(),
                checkout.returnUrl()));
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
        String transactionId = reference.startsWith(PREFIX) ? reference.substring(PREFIX.length()) : reference;
        Reply reply = transport.send("GET",
                "api/v1/payments/verify/" + URLEncoder.encode(transactionId, StandardCharsets.UTF_8), null);
        if (reply.status() == 404) {
            return Optional.empty(); // JJuma has no such payment: the purchase fails, and the student may pay again
        }
        JsonNode data = parsed(reply).path("data");
        if (reply.status() != 200 || !data.isObject()) {
            return Optional.of(new PaymentCheck(Outcome.PENDING, null)); // JJuma unreachable: an outage never fails one
        }
        Money amount = amountOf(data);
        return Optional.of(switch (data.path("status").asString("").toLowerCase()) {
            case "successful" -> new PaymentCheck(Outcome.SUCCEEDED, amount);
            case "failed", "refunded", "reversed" -> new PaymentCheck(Outcome.FAILED, amount);
            case "cancelled" -> new PaymentCheck(Outcome.CANCELLED, amount);
            default -> new PaymentCheck(Outcome.PENDING, amount); // pending, flagged for review, or a status JJuma adds later
        });
    }

    private static Map<String, Object> payment(String reference, Money amount, String method, String email, String name,
                                               String returnUrl) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amount.amount());
        body.put("currency", amount.currency().getCurrencyCode());
        body.put("payment_method", method);
        body.put("customer_name", name);
        body.put("customer_email", email);
        body.put("external_order_id", reference);
        body.put("idempotency_key", reference);
        body.put("redirect_url", returnUrl);
        body.put("cancel_redirect_url", returnUrl);
        return body;
    }

    private Opened create(Map<String, Object> body) {
        Reply reply = transport.send("POST", "api/v1/payments/create", JSON.writeValueAsString(body));
        JsonNode answer = parsed(reply);
        if (reply.status() == 429 || reply.status() >= 500) {
            throw new IllegalStateException("Payments are not available right now. Please try again in a few minutes.");
        }
        JsonNode data = answer.path("data");
        if (reply.status() >= 400 || !answer.path("success").asBoolean(false)) {
            throw new IllegalArgumentException("The payment could not start: "
                    + answer.path("message").asString("JJuma refused it"));
        }
        String transactionId = data.path("transaction_id").asString("");
        String page = data.path("payment_url").asString(data.path("checkout_url").asString(""));
        if (transactionId.isBlank() || page.isBlank()) {
            throw new IllegalStateException("JJuma did not open a payment page. Please try again in a few minutes.");
        }
        return new Opened(PREFIX + transactionId, Optional.of(page));
    }

    private static Money amountOf(JsonNode data) {
        String currency = data.path("currency").asString("");
        String amount = data.path("amount").asString("");
        if (currency.isBlank() || !amount.matches("\\d+(\\.\\d+)?")) {
            return null;
        }
        try {
            return new Money(new BigDecimal(amount), Currency.getInstance(currency));
        } catch (IllegalArgumentException notAnAmountThePlatformTakes) {
            return null;
        }
    }

    private static JsonNode parsed(Reply reply) {
        try {
            return JSON.readTree(reply.body() == null || reply.body().isBlank() ? "{}" : reply.body());
        } catch (RuntimeException notJson) {
            return JSON.createObjectNode();
        }
    }
}
