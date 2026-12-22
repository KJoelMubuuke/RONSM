package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.TooManySignInAttemptsException;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthenticationServiceTest {

    private static final String PASSWORD = "correct-horse";

    private final AccountsFixture fx = new AccountsFixture();
    private final AuthenticationService auth = fx.authentication;

    @Nested
    class Registration {

        /** FR-001. */
        @Test
        void aStudentCanRegisterWithAnEmailAddressAndSignIn() {
            UserId id = auth.register("amina@example.com", PASSWORD);

            SignedIn signedIn = auth.signIn("amina@example.com", PASSWORD);

            assertEquals(id, signedIn.userId());
        }

        /** FR-001. */
        @Test
        void aStudentCanRegisterWithAPhoneNumberAndSignIn() {
            UserId id = auth.register("+256 772 123456", PASSWORD);

            assertEquals(id, auth.signIn("+256772123456", PASSWORD).userId());
        }

        /** Assumption A-12. */
        @Test
        void selfRegisteredAccountsAreStudents() {
            auth.register("amina@example.com", PASSWORD);

            assertEquals(Role.STUDENT, auth.signIn("amina@example.com", PASSWORD).role());
        }

        /** Assumption A-13: one account per contact, emails compared ignoring case. */
        @Test
        void aContactCanOnlyBeRegisteredOnce() {
            auth.register("amina@example.com", PASSWORD);

            assertThrows(ConflictException.class, () -> auth.register("AMINA@example.com", "another-password"));
        }

        /** SRS 7.3: secure password hashing. */
        @Test
        void thePasswordIsNeverStoredAsTyped() {
            UserId id = auth.register("amina@example.com", PASSWORD);

            String stored = fx.accounts.findById(id).orElseThrow().passwordHash().value();

            assertFalse(stored.contains(PASSWORD));
        }

        @Test
        void registrationIsAnnouncedToOtherModules() {
            auth.register("amina@example.com", PASSWORD);

            assertEquals(List.of(AccountsFixture.USER_REGISTERED), fx.eventTypes());
        }

        /** Assumption A-12: the first administrator is created once, when the system is set up. */
        @Test
        void onlyOneFirstAdministratorCanBeCreated() {
            auth.registerFirstAdministrator("admin@example.com", PASSWORD);

            assertEquals(Role.ADMINISTRATOR, auth.signIn("admin@example.com", PASSWORD).role());
            assertThrows(ConflictException.class, () -> auth.registerFirstAdministrator("other@example.com", PASSWORD));
        }
    }

    /** SRS 7.3: rate-limit sensitive endpoints; the numbers are assumption A-47. */
    @Nested
    class GuessingPasswords {

        private static final String AMINA = "amina@example.com";
        private final SignInLimit limit = SignInLimit.defaults();

        private void guess(String contact, int times) {
            for (int i = 0; i < times; i++) {
                assertThrows(AccessDeniedException.class, () -> auth.signIn(contact, "wrong-password"));
            }
        }

        @Test
        void afterTooManyWrongPasswordsEvenTheRightOneIsRefusedForAWhile() {
            auth.register(AMINA, PASSWORD);
            guess(AMINA, limit.attempts());

            TooManySignInAttemptsException refused =
                    assertThrows(TooManySignInAttemptsException.class, () -> auth.signIn(AMINA, PASSWORD));

            assertEquals(limit.window(), refused.remaining());
            assertTrue(refused.getMessage().contains("15 minutes"), refused.getMessage());
        }

        @Test
        void theStudentCanSignInAgainOnceTheWaitIsOver() {
            auth.register(AMINA, PASSWORD);
            guess(AMINA, limit.attempts());

            fx.clock.advance(limit.window());

            assertDoesNotThrow(() -> auth.signIn(AMINA, PASSWORD));
        }

        @Test
        void tryingWhileBlockedDoesNotMakeTheWaitLonger() {
            auth.register(AMINA, PASSWORD);
            guess(AMINA, limit.attempts());
            fx.clock.advance(limit.window().minusMinutes(1));

            TooManySignInAttemptsException refused =
                    assertThrows(TooManySignInAttemptsException.class, () -> auth.signIn(AMINA, "wrong-password"));

            assertEquals(Duration.ofMinutes(1), refused.remaining());
            fx.clock.advance(Duration.ofMinutes(1));
            assertDoesNotThrow(() -> auth.signIn(AMINA, PASSWORD));
        }

        @Test
        void signingInForgetsEarlierMistakes() {
            auth.register(AMINA, PASSWORD);
            guess(AMINA, limit.attempts() - 1);
            auth.signIn(AMINA, PASSWORD);

            guess(AMINA, limit.attempts() - 1);

            assertDoesNotThrow(() -> auth.signIn(AMINA, PASSWORD));
        }

        /** Another student is not locked out, and writing the same contact differently gives no extra guesses. */
        @Test
        void theCountIsPerAccountHoweverTheContactIsWritten() {
            auth.register(AMINA, PASSWORD);
            auth.register("brian@example.com", PASSWORD);
            guess(AMINA, limit.attempts() - 1);
            guess("AMINA@Example.com", 1);

            assertThrows(TooManySignInAttemptsException.class, () -> auth.signIn(AMINA, PASSWORD));
            assertDoesNotThrow(() -> auth.signIn("brian@example.com", PASSWORD));
        }

        /** FR-002: the refusal must not reveal which contacts have an account. */
        @Test
        void anUnknownContactIsRefusedTheSameWay() {
            guess("nobody@example.com", limit.attempts());

            assertThrows(TooManySignInAttemptsException.class, () -> auth.signIn("nobody@example.com", PASSWORD));
        }

        @Test
        void aStudentAlreadySignedInStaysSignedIn() {
            auth.register(AMINA, PASSWORD);
            String token = auth.signIn(AMINA, PASSWORD).token();
            guess(AMINA, limit.attempts());

            assertDoesNotThrow(() -> auth.authenticate(token));
        }
    }

    @Nested
    class SignInAndSessions {

        /** FR-002: wrong password and unknown contact look the same, so accounts cannot be discovered. */
        @Test
        void wrongPasswordAndUnknownContactAreDeniedAlike() {
            auth.register("amina@example.com", PASSWORD);

            AccessDeniedException wrongPassword =
                    assertThrows(AccessDeniedException.class, () -> auth.signIn("amina@example.com", "wrong-password"));
            AccessDeniedException unknown =
                    assertThrows(AccessDeniedException.class, () -> auth.signIn("nobody@example.com", PASSWORD));

            assertEquals(wrongPassword.getMessage(), unknown.getMessage());
        }

        /** FR-009: the session tells every use case who is acting and with which role. */
        @Test
        void aSessionTokenIdentifiesTheActorAndRole() {
            UserId id = auth.register("amina@example.com", PASSWORD);
            String token = auth.signIn("amina@example.com", PASSWORD).token();

            assertEquals(new Actor(id, Role.STUDENT), auth.authenticate(token));
        }

        /** SRS 7.3 + assumption A-09. */
        @Test
        void sessionsExpire() {
            auth.register("amina@example.com", PASSWORD);
            String token = auth.signIn("amina@example.com", PASSWORD).token();

            fx.clock.advance(SecuritySettings.defaults().sessionLifetime());

            assertThrows(AccessDeniedException.class, () -> auth.authenticate(token));
        }

        /** FR-007: secure logout. */
        @Test
        void signingOutEndsTheSession() {
            auth.register("amina@example.com", PASSWORD);
            String token = auth.signIn("amina@example.com", PASSWORD).token();

            auth.signOut(token);

            assertThrows(AccessDeniedException.class, () -> auth.authenticate(token));
        }

        @Test
        void anUnknownTokenIsDenied() {
            assertThrows(AccessDeniedException.class, () -> auth.authenticate("made-up"));
        }
    }

    @Nested
    class PasswordReset {

        /** FR-003. */
        @Test
        void aResetCodeIsSentToTheRegisteredContact() {
            auth.register("amina@example.com", PASSWORD);

            auth.requestPasswordReset("amina@example.com");

            assertEquals(1, fx.sentMessages.size());
            assertTrue(fx.sentMessages.getFirst().startsWith("amina@example.com <- "));
            assertTrue(fx.sentMessages.getFirst().contains(fx.lastToken()));
        }

        /** A-11: someone who asked for deletion and forgot the password can reset it, sign in and keep the account. */
        @Test
        void anAccountAwaitingDeletionCanResetItsPasswordAndSignInToKeepIt() {
            UserId amina = auth.register("amina@example.com", PASSWORD);
            fx.profiles.requestAccountDeletion(new Actor(amina, Role.STUDENT));

            auth.requestPasswordReset("amina@example.com");
            auth.resetPassword(fx.lastToken(), "new-password-1");
            auth.signIn("amina@example.com", "new-password-1");

            assertEquals(AccountStatus.ACTIVE, fx.accounts.findById(amina).orElseThrow().status());
        }

        /** SRS 7.3, A-49: at most three codes an hour, so nobody can flood a contact or use up the email allowance. */
        @Test
        void aContactIsSentAtMostThreeCodesAnHour() {
            auth.register("amina@example.com", PASSWORD);

            for (int request = 0; request < 5; request++) {
                auth.requestPasswordReset("amina@example.com");
            }
            assertEquals(3, fx.sentMessages.size());

            fx.clock.advance(Duration.ofHours(1));
            auth.requestPasswordReset("amina@example.com");
            assertEquals(4, fx.sentMessages.size());
        }

        /** A-49: the message links to the web app's reset page with the code filled in, when that page is known. */
        @Test
        void theMessageLinksToTheResetPageWithTheCode() {
            AuthenticationService linking = fx.authenticationWith(
                    SecuritySettings.defaults().withResetPage("https://ronsm.example/accounts/pages/reset-password/ResetPassword.html"));
            linking.register("amina@example.com", PASSWORD);

            linking.requestPasswordReset("amina@example.com");

            assertTrue(fx.sentMessages.getLast().contains(
                    "https://ronsm.example/accounts/pages/reset-password/ResetPassword.html?code=" + fx.lastToken()));
            assertFalse(fx.sentMessages.getFirst().isEmpty());
        }

        /** Assumption A-10: unknown contacts get no message and no error, so accounts cannot be discovered. */
        @Test
        void anUnknownContactReceivesNothing() {
            auth.requestPasswordReset("nobody@example.com");

            assertTrue(fx.sentMessages.isEmpty());
        }

        @Test
        void theCodeReplacesThePassword() {
            auth.register("amina@example.com", PASSWORD);
            auth.requestPasswordReset("amina@example.com");

            auth.resetPassword(fx.lastToken(), "new-password-1");

            assertThrows(AccessDeniedException.class, () -> auth.signIn("amina@example.com", PASSWORD));
            assertEquals(Role.STUDENT, auth.signIn("amina@example.com", "new-password-1").role());
        }

        @Test
        void aCodeWorksOnlyOnce() {
            auth.register("amina@example.com", PASSWORD);
            auth.requestPasswordReset("amina@example.com");
            String code = fx.lastToken();
            auth.resetPassword(code, "new-password-1");

            assertThrows(AccessDeniedException.class, () -> auth.resetPassword(code, "new-password-2"));
        }

        /** Assumption A-10. */
        @Test
        void anExpiredCodeIsRefused() {
            auth.register("amina@example.com", PASSWORD);
            auth.requestPasswordReset("amina@example.com");

            fx.clock.advance(SecuritySettings.defaults().resetCodeLifetime().plus(Duration.ofSeconds(1)));

            assertThrows(AccessDeniedException.class, () -> auth.resetPassword(fx.lastToken(), "new-password-1"));
        }

        /** SRS 6.9: account-security events are notified; old sessions stop working. */
        @Test
        void resettingThePasswordEndsOldSessionsAndIsAnnounced() {
            auth.register("amina@example.com", PASSWORD);
            String oldSession = auth.signIn("amina@example.com", PASSWORD).token();
            auth.requestPasswordReset("amina@example.com");

            auth.resetPassword(fx.lastToken(), "new-password-1");

            assertThrows(AccessDeniedException.class, () -> auth.authenticate(oldSession));
            assertTrue(fx.eventTypes().contains(AccountsFixture.PASSWORD_CHANGED));
        }

        @Test
        void theNewPasswordMustFollowThePasswordPolicy() {
            auth.register("amina@example.com", PASSWORD);
            auth.requestPasswordReset("amina@example.com");

            assertThrows(IllegalArgumentException.class, () -> auth.resetPassword(fx.lastToken(), "short"));
        }
    }

    /** SRS 7.3, 16.3: a signed-in user changes their password by giving the current one (A-40). */
    @Nested
    class PasswordChange {

        private String session() {
            auth.register("amina@example.com", PASSWORD);
            return auth.signIn("amina@example.com", PASSWORD).token();
        }

        @Test
        void theNewPasswordSignsInAndTheOldOneNoLonger() {
            Actor amina = auth.authenticate(session());

            auth.changePassword(amina, PASSWORD, "new-password-1");

            assertDoesNotThrow(() -> auth.signIn("amina@example.com", "new-password-1"));
            assertThrows(AccessDeniedException.class, () -> auth.signIn("amina@example.com", PASSWORD));
        }

        @Test
        void aWrongCurrentPasswordChangesNothing() {
            Actor amina = auth.authenticate(session());

            assertThrows(IllegalArgumentException.class, () -> auth.changePassword(amina, "wrong-password", "new-password-1"));
            assertDoesNotThrow(() -> auth.signIn("amina@example.com", PASSWORD));
        }

        /** SRS 6.9, A-40: every session ends, this one too, and the change is announced. */
        @Test
        void changingThePasswordEndsEverySessionAndIsAnnounced() {
            String session = session();

            auth.changePassword(auth.authenticate(session), PASSWORD, "new-password-1");

            assertThrows(AccessDeniedException.class, () -> auth.authenticate(session));
            assertTrue(fx.eventTypes().contains(AccountsFixture.PASSWORD_CHANGED));
        }

        @Test
        void theNewPasswordMustFollowThePasswordPolicy() {
            Actor amina = auth.authenticate(session());

            assertThrows(IllegalArgumentException.class, () -> auth.changePassword(amina, PASSWORD, "short"));
        }
    }
}
