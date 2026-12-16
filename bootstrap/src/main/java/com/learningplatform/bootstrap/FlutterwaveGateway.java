package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import com.learningplatform.commerce.application.port.PaymentCheck;
import com.learningplatform.commerce.application.port.PaymentCheck.Outcome;
import com.learningplatform.commerce.application.port.PaymentGateway;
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
import java.time.Instant;
import java.util.Currency;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Mobile money in Uganda through Flutterwave's v3 API (A-43): MTN and Airtel, in UGX. {@link #start} asks Flutterwave to
 * collect a purchase's price from the student's number; Flutterwave usually answers with a short page of its own where
 * the student confirms, after which their phone asks for the Mobile Money PIN. {@link #check} asks Flutterwave how the
 * payment ended, which is the only thing that lets the platform grant a guide (FR-045, SRS 7.3).
 * <p>
 * References start with {@value #PREFIX} and carry the purchase and the second the charge began, so a payment
 * Flutterwave never registered can be told apart from one it has not registered yet.
 */
final class FlutterwaveGateway implements PaymentGateway {

    static final String PREFIX = "FLW-";
    private static final Set<String> NETWORKS = Set.of("MTN", "AIRTEL");
    private static final Duration GRACE = Duration.ofMinutes(30);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** One call to Flutterwave: {@code path} is relative to https://api.flutterwave.com/, {@code body} JSON or null. */
    interface Transport {
        Reply send(String method, String path, String body);
    }

    record Reply(int status, String body) {
    }

    /** What to collect, from whom, and where Flutterwave sends the student back to. */
    record Charge(String reference, Money amount, String email, String phoneNumber, String network, String fullName,
                  String returnUrl) {
    }

    private final Transport transport;
    private final Clock clock;

    FlutterwaveGateway(Transport transport, Clock clock) {
        this.transport = Objects.requireNonNull(transport);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Flutterwave's servers, with the secret key (FLWSECK_TEST-… in test mode, FLWSECK-… live). */
    static FlutterwaveGateway connect(String secretKey, Clock clock) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return new FlutterwaveGateway((method, path, body) -> {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("https://api.flutterwave.com/" + path))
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

    String newReference(String purchaseId) {
        return PREFIX + purchaseId + "-" + clock.instant().getEpochSecond();
    }

    /** Starts the charge; gives the Flutterwave page the student must open, or empty if the prompt goes to the phone. */
    Optional<String> start(Charge charge) {
        String network = charge.network() == null ? "" : charge.network().strip().toUpperCase();
        if (!NETWORKS.contains(network)) {
            throw new IllegalArgumentException("Choose MTN or Airtel for mobile money");
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tx_ref", charge.reference());
        body.put("amount", charge.amount().amount());
        body.put("currency", charge.amount().currency().getCurrencyCode());
        body.put("email", charge.email());
        body.put("phone_number", ugandanNumber(charge.phoneNumber()));
        body.put("network", network);
        body.put("fullname", charge.fullName());
        body.put("redirect_url", charge.returnUrl());
        Reply reply = transport.send("POST", "v3/charges?type=mobile_money_uganda", JSON.writeValueAsString(body));
        JsonNode answer = parsed(reply);
        if (reply.status() >= 500) {
            throw new IllegalStateException("Mobile money is not available right now. Please try again in a few minutes.");
        }
        if (reply.status() >= 400 || !"success".equals(answer.path("status").asString(""))) {
            throw new IllegalArgumentException("The mobile money payment could not start: "
                    + answer.path("message").asString("Flutterwave refused it"));
        }
        JsonNode authorization = answer.path("meta").path("authorization");
        return "redirect".equals(authorization.path("mode").asString(""))
                ? Optional.of(authorization.path("redirect").asString()).filter(link -> !link.isBlank())
                : Optional.empty();
    }

    @Override
    public Optional<PaymentCheck> check(PaymentMethod method, String reference) {
        Reply reply = transport.send("GET",
                "v3/transactions/verify_by_reference?tx_ref=" + URLEncoder.encode(reference, StandardCharsets.UTF_8), null);
        JsonNode answer = parsed(reply);
        JsonNode data = answer.path("data");
        if (reply.status() == 200 && "success".equals(answer.path("status").asString("")) && data.isObject()) {
            Money amount = amountOf(data);
            return Optional.of(switch (data.path("status").asString("").toLowerCase()) {
                case "successful" -> new PaymentCheck(Outcome.SUCCEEDED, amount);
                case "failed" -> new PaymentCheck(Outcome.FAILED, amount);
                case "cancelled" -> new PaymentCheck(Outcome.CANCELLED, amount);
                default -> new PaymentCheck(Outcome.PENDING, amount);
            });
        }
        boolean unknown = reply.status() < 500 && answer.path("message").asString("").toLowerCase().contains("no transaction");
        if (unknown && startOf(reference).map(start -> clock.instant().isAfter(start.plus(GRACE))).orElse(true)) {
            return Optional.empty(); // never registered: the purchase fails, and the student may pay again
        }
        return Optional.of(new PaymentCheck(Outcome.PENDING, null)); // not registered yet, or Flutterwave unreachable
    }

    /** 0771234567, +256 771 234 567 or 771234567 become 256771234567, as Flutterwave expects. */
    static String ugandanNumber(String given) {
        String digits = given == null ? "" : given.replaceAll("[\\s()+-]", "");
        if (digits.matches("0\\d{9}")) {
            digits = "256" + digits.substring(1);
        } else if (digits.matches("7\\d{8}")) {
            digits = "256" + digits;
        }
        if (!digits.matches("2567\\d{8}")) {
            throw new IllegalArgumentException("Enter a Ugandan mobile number such as 0771234567");
        }
        return digits;
    }

    private static Money amountOf(JsonNode data) {
        if (!data.path("amount").isNumber() || data.path("currency").asString("").isBlank()) {
            return null;
        }
        return new Money(new BigDecimal(data.path("amount").asString()), Currency.getInstance(data.path("currency").asString()));
    }

    private static Optional<Instant> startOf(String reference) {
        int dash = reference.lastIndexOf('-');
        try {
            return Optional.of(Instant.ofEpochSecond(Long.parseLong(reference.substring(dash + 1))));
        } catch (NumberFormatException | IndexOutOfBoundsException notOurs) {
            return Optional.empty();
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
