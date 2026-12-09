package com.learningplatform.accounts.domain;

import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

        /** FR-007: a signed-out session stays signed out after a restart. */
        @Test
        void aStoredSessionIsRestoredWithItsRevocation() {
            UserId user = UserId.generate();

            Session revoked = Session.restore("token", user, NOW, NOW.plus(Duration.ofDays(30)), Optional.of(NOW.plusSeconds(5)));
            Session active = Session.restore("other", user, NOW, NOW.plus(Duration.ofDays(30)), Optional.empty());

            assertFalse(revoked.isActiveAt(NOW.plusSeconds(10)));
            assertEquals(NOW, revoked.issuedAt());
            assertEquals(Optional.of(NOW.plusSeconds(5)), revoked.revokedAt());
            assertTrue(active.isActiveAt(NOW.plusSeconds(10)));
            assertEquals(Optional.empty(), active.revokedAt());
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

        /** Assumption A-10: a used code stays used after a restart. */
        @Test
        void aStoredResetCodeIsRestoredWithItsUse() {
            UserId user = UserId.generate();
            Instant expiry = NOW.plus(Duration.ofHours(1));

            PasswordResetToken used = PasswordResetToken.restore("code", user, expiry, Optional.of(NOW));
            PasswordResetToken unused = PasswordResetToken.restore("other", user, expiry, Optional.empty());

            assertFalse(used.isUsableAt(NOW.plusSeconds(1)));
            assertEquals(Optional.of(NOW), used.usedAt());
            assertEquals(expiry, used.expiresAt());
            assertTrue(unused.isUsableAt(NOW.plusSeconds(1)));
        }
    }
}
