package com.learningplatform.accounts.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Assumption A-07: at least 8 characters (the minimum in NIST SP 800-63B); the SRS gives no rule. */
class PasswordPolicyTest {

    @Test
    void passwordsShorterThanEightCharactersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.requireAcceptable("short12"));
    }

    @Test
    void anEightCharacterPasswordIsAccepted() {
        assertDoesNotThrow(() -> PasswordPolicy.requireAcceptable("eight123"));
    }

    @Test
    void aMissingPasswordIsRejected() {
        assertThrows(NullPointerException.class, () -> PasswordPolicy.requireAcceptable(null));
    }
}
