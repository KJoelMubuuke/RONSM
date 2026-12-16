package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.api.PaymentMethod;

import java.util.List;
import java.util.Locale;

/**
 * The ways to pay that are switched on (FR-065). The SRS leaves the providers to be confirmed before release
 * (SRS 6.8, 20 item 57), so the mode comes from {@code PLATFORM_PAYMENTS_MODE}:
 * <ul>
 *     <li>unset or {@code none}: nothing can be paid yet;</li>
 *     <li>{@code test}: mobile money through the test provider, where no money moves (A-38);</li>
 *     <li>{@code flutterwave}: MTN and Airtel Mobile Money through Flutterwave, for real money (A-43).</li>
 * </ul>
 * {@code provider} names which of them takes the payments: {@code none}, {@code test} or {@code flutterwave}.
 */
public record PaymentOptions(List<PaymentMethod> methods, boolean testMode, String provider) {

    public PaymentOptions {
        methods = List.copyOf(methods);
    }

    public static PaymentOptions forMode(String mode) {
        return switch (mode == null ? "" : mode.strip().toLowerCase(Locale.ROOT)) {
            case "", "none" -> new PaymentOptions(List.of(), false, "none");
            case "test" -> new PaymentOptions(List.of(PaymentMethod.MOBILE_MONEY), true, "test");
            case "flutterwave" -> new PaymentOptions(List.of(PaymentMethod.MOBILE_MONEY), false, "flutterwave");
            default -> throw new IllegalArgumentException(
                    "Unknown payment mode '" + mode + "': use test or flutterwave, or leave PLATFORM_PAYMENTS_MODE unset");
        };
    }

    /** One of the ways to pay that are switched on; any other is a bad request. */
    PaymentMethod require(String method) {
        return methods.stream()
                .filter(offered -> offered.name().equals(method))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(methods.isEmpty()
                        ? "Payments are not available yet"
                        : "Pay with one of " + methods + ", not " + method));
    }
}
