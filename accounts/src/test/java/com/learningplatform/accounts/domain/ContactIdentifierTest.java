package com.learningplatform.accounts.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** FR-001: register with an email address or a supported phone number. */
class ContactIdentifierTest {

    @Test
    void anEmailAddressIsRecognisedAndStoredInLowerCase() {
        ContactIdentifier contact = ContactIdentifier.parse("  Amina.K@Example.COM ");

        assertInstanceOf(EmailAddress.class, contact);
        assertEquals("amina.k@example.com", contact.value());
    }

    /** Assumption A-08: phone numbers are written in international (E.164) form. */
    @Test
    void aPhoneNumberIsRecognisedWithSpacesRemoved() {
        ContactIdentifier contact = ContactIdentifier.parse("+256 772 123 456");

        assertInstanceOf(PhoneNumber.class, contact);
        assertEquals("+256772123456", contact.value());
    }

    @ParameterizedTest
    @ValueSource(strings = {"amina@", "@example.com", "amina@example", "amina example@x.com"})
    void malformedEmailAddressesAreRejected(String email) {
        assertThrows(IllegalArgumentException.class, () -> ContactIdentifier.parse(email));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0772123456", "+256", "+256-77x-123", ""})
    void phoneNumbersWithoutAnInternationalPrefixOrDigitsAreRejected(String phone) {
        assertThrows(IllegalArgumentException.class, () -> ContactIdentifier.parse(phone));
    }
}
