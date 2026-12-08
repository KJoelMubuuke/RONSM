package com.learningplatform.accounts.domain;

import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 7.3: secure session and token management (assumptions A-09, A-10 set the lifetimes). */
class SessionAndResetTokenTest {

    private static final Instant NOW = Instant.parse("2026-02-01T09:00:00Z");

    @Nested
    class Sessions {

        private final Session session = new Session("token", UserId.generate(), NOW, NOW.plus(Duration.ofDays(30)));

        @Test
        void aSessionIsActiveUntilItExpires() {
            assertTrue(session.isActiveAt(NOW.plus(Duration.ofDays(29))));
            assertFalse(session.isActiveAt(NOW.plus(Duration.ofDays(30))));
        }

        /** FR-007: secure logout. */
        @Test
        void aRevokedSessionIsNoLongerActive() {
            session.revoke(NOW.plusSeconds(1));

            assertFalse(session.isActiveAt(NOW.plusSeconds(2)));
        }

        @Test
        void aSessionMustExpireAfterItIsIssued() {
            assertThrows(IllegalArgumentException.class, () -> new Session("token", UserId.generate(), NOW, NOW));
        }
    }

    @Nested
    class PasswordResetTokens {

        private final PasswordResetToken token = new PasswordResetToken("code", UserId.generate(), NOW.plus(Duration.ofHours(1)));

        @Test
        void aResetCodeCanBeUsedOnlyOnce() {
            token.markUsed(NOW);

            assertFalse(token.isUsableAt(NOW));
            assertThrows(IllegalStateException.class, () -> token.markUsed(NOW));
        }

        @Test
        void anExpiredResetCodeCannotBeUsed() {
            Instant later = NOW.plus(Duration.ofHours(2));

            assertFalse(token.isUsableAt(later));
            assertThrows(IllegalStateException.class, () -> token.markUsed(later));
        }
    }
}
