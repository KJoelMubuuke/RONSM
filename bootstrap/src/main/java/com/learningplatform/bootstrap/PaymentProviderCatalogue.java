package com.learningplatform.bootstrap;

import com.learningplatform.commerce.api.PaymentMethod;
import org.springframework.core.env.Environment;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every real payment provider the platform can take payments through, by its PLATFORM_PAYMENTS_MODE name (A-43, A-44),
 * with the ways to pay it takes.
 * <p>
 * This is the one place that names providers. Adding one is its adapter (a {@link MobileMoneyProvider}, a
 * {@link CardProvider} or both) and one entry here: the checkouts, {@link PaymentProviders} and the purchases stay as
 * they are (open/closed).
 */
final class PaymentProviderCatalogue {

    /** Connects a provider with its settings; a missing setting stops the start-up. */
    interface Connector {
        PaymentProvider connect(Environment environment, Clock clock);
    }

    /** A provider: its PLATFORM_PAYMENTS_MODE name, the prefix of its references, what it takes, and how to connect it. */
    record Entry(String mode, String prefix, List<PaymentMethod> methods, Connector connector) {

        Entry {
            methods = List.copyOf(methods);
        }
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry("flutterwave", FlutterwaveGateway.PREFIX, List.of(PaymentMethod.MOBILE_MONEY),
                    (environment, clock) -> FlutterwaveGateway.connect(required(environment, "flutterwave",
                            "platform.flutterwave.secret.key", "PLATFORM_FLUTTERWAVE_SECRET_KEY"), clock)),
            new Entry("jjuma", JjumaGateway.PREFIX, List.of(PaymentMethod.MOBILE_MONEY, PaymentMethod.CARD),
                    (environment, clock) -> JjumaGateway.connect(required(environment, "jjuma",
                            "platform.jjuma.secret.key", "PLATFORM_JJUMA_SECRET_KEY"), clock)));

    private PaymentProviderCatalogue() {
    }

    /** The real providers' PLATFORM_PAYMENTS_MODE names, each with the ways to pay it takes. */
    static Map<String, List<PaymentMethod>> methodsByMode() {
        return ENTRIES.stream().collect(Collectors.toUnmodifiableMap(Entry::mode, Entry::methods));
    }

    /** The reference prefixes of the real providers, switched on or not. */
    static Set<String> prefixes() {
        return ENTRIES.stream().map(Entry::prefix).collect(Collectors.toUnmodifiableSet());
    }

    static Optional<Entry> forMode(String mode) {
        return ENTRIES.stream().filter(entry -> entry.mode().equals(mode)).findFirst();
    }

    /** A setting the provider cannot work without; a site never offers a payment it cannot take. */
    static String required(Environment environment, String mode, String property, String variable) {
        String value = environment.getProperty(property, "").strip();
        if (value.isEmpty()) {
            throw new IllegalStateException("PLATFORM_PAYMENTS_MODE=" + mode + " needs " + variable);
        }
        return value;
    }
}
