package com.learningplatform.bootstrap;

import org.springframework.core.env.Environment;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every real Mobile Money provider the platform can take payments through, by its PLATFORM_PAYMENTS_MODE name (A-43).
 * <p>
 * This is the one place that names providers. Adding one is its {@link MobileMoneyProvider} adapter and one entry
 * here: the checkout, {@link PaymentProviders} and the purchases stay as they are (open/closed).
 */
final class MobileMoneyCatalogue {

    /** Connects a provider with its settings; a missing setting stops the start-up. */
    interface Connector {
        MobileMoneyProvider connect(Environment environment, Clock clock);
    }

    /** A provider: its PLATFORM_PAYMENTS_MODE name, the prefix of its references, and how to connect it. */
    record Entry(String mode, String prefix, Connector connector) {
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry("flutterwave", FlutterwaveGateway.PREFIX, (environment, clock) -> FlutterwaveGateway.connect(
                    required(environment, "flutterwave", "platform.flutterwave.secret.key", "PLATFORM_FLUTTERWAVE_SECRET_KEY"),
                    clock)));

    private MobileMoneyCatalogue() {
    }

    /** The PLATFORM_PAYMENTS_MODE names of the real providers. */
    static Set<String> modes() {
        return ENTRIES.stream().map(Entry::mode).collect(Collectors.toUnmodifiableSet());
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
