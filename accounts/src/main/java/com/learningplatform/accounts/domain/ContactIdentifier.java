package com.learningplatform.accounts.domain;

/**
 * How a user registers and signs in: an email address or a phone number (FR-001).
 * Sealed, so code that handles a contact knows there are exactly these two kinds.
 */
public sealed interface ContactIdentifier permits EmailAddress, PhoneNumber {

    /** The normalised text, e.g. "amina@example.com" or "+256772123456". */
    String value();

    /** Anything containing '@' is read as an email address; everything else as a phone number. */
    static ContactIdentifier parse(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("A contact (email or phone number) is required");
        }
        return raw.contains("@") ? new EmailAddress(raw) : new PhoneNumber(raw);
    }
}
