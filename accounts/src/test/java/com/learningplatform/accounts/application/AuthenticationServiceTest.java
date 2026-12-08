package com.learningplatform.accounts.application;

import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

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
}
