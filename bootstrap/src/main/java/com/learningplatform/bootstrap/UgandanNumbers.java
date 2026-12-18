package com.learningplatform.bootstrap;

/** Ugandan mobile numbers as students type them, in the one form every payment provider is sent (A-43, A-45). */
final class UgandanNumbers {

    private UgandanNumbers() {
    }

    /** 0771234567, +256 771 234 567 or 771234567 become 256771234567; anything else is refused. */
    static String international(String given) {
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
}
