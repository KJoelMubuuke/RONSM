package com.learningplatform.restapi.commerce;

import com.learningplatform.commerce.api.PaymentMethod;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * The ways to pay that are switched on (FR-065). The SRS leaves the providers to be confirmed before release
 * (SRS 6.8, 20 item 57), so the mode comes from {@code PLATFORM_PAYMENTS_MODE}:
 * <ul>
 *     <li>unset or {@code none}: nothing can be paid yet;</li>
 *     <li>{@code test}: Mobile Money and cards through the test provider, where no money moves (A-38, A-44);</li>
 *     <li>the name of a real payment provider, such as {@code flutterwave}: the ways to pay it takes, for real money
 *     (A-43, A-44).</li>
 * </ul>
 * The real providers and what they take are given by the caller, so this record names none of them. {@code provider}
 * says which provider takes the payments: {@code none}, {@code test} or the real provider's name.
 */
public record PaymentOptions(List<PaymentMethod> methods, boolean testMode, String provider) {

    public PaymentOptions {
        methods = List.copyOf(methods);
    }

    public static PaymentOptions forMode(String mode, Map<String, List<PaymentMethod>> realProviders) {
        String chosen = mode == null ? "" : mode.strip().toLowerCase(Locale.ROOT);
        if (chosen.isEmpty() || chosen.equals("none")) {
            return new PaymentOptions(List.of(), false, "none");
        }
        if (chosen.equals("test")) {
            return new PaymentOptions(List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD), true, "test");
        }
        if (realProviders.containsKey(chosen)) {
            return new PaymentOptions(realProviders.get(chosen), false, chosen);
        }
        throw new IllegalArgumentException("Unknown payment mode '" + mode + "': use test or one of "
                + new TreeSet<>(realProviders.keySet()) + ", or leave PLATFORM_PAYMENTS_MODE unset");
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
