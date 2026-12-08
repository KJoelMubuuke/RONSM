package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.domain.PasswordHash;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 7.3: "Use secure password hashing if passwords are managed directly". */
class Pbkdf2PasswordHasherTest {

    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);

    @Test
    void theRightPasswordMatchesItsHash() {
        PasswordHash hash = hasher.hash("correct-horse");

        assertTrue(hasher.matches("correct-horse", hash));
        assertFalse(hasher.matches("wrong-horse", hash));
    }

    @Test
    void theSamePasswordHashesDifferentlyEachTimeBecauseOfTheSalt() {
        assertNotEquals(hasher.hash("correct-horse"), hasher.hash("correct-horse"));
    }

    @Test
    void aMalformedStoredHashNeverMatches() {
        assertFalse(hasher.matches("correct-horse", new PasswordHash("not-a-pbkdf2-hash")));
    }
}
