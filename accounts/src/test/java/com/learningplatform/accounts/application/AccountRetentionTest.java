package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.AccountErased;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How long accounts are kept (SRS 16.3): an account is erased 30 days after its deletion was requested (A-11), and a
 * student's account after two years without signing in, with a warning 30 days before (A-50). Erasing announces
 * {@link AccountErased}, so every module removes what it keeps for that user.
 */
class AccountRetentionTest {

    private static final String PASSWORD = "a-good-password";

    private final AccountsFixture fx = new AccountsFixture();
    private final AuthenticationService auth = fx.authentication;

    private UserId student(String contact) {
        return auth.register(contact, PASSWORD);
    }

    private boolean exists(UserId user) {
        return fx.accounts.findById(user).isPresent();
    }

    private List<AccountErased> erased() {
        return fx.events.stream().filter(AccountErased.class::isInstance).map(AccountErased.class::cast).toList();
    }

    @Nested
    class DeletionRequests {

        @Test
        void anAccountIsErasedThirtyDaysAfterItsDeletionWasRequested() {
            UserId amina = student("amina@example.com");
            fx.profiles.requestAccountDeletion(new Actor(amina, Role.STUDENT));

            fx.clock.advance(Duration.ofDays(30).minusMinutes(1));
            fx.retention.apply();
            assertTrue(exists(amina), "not before the thirty days are over");

            fx.clock.advance(Duration.ofMinutes(2));
            fx.retention.apply();
            assertFalse(exists(amina));
            assertEquals(List.of(new AccountErased(amina, fx.clock.instant())), erased());
            assertTrue(fx.accounts.findByContact(ContactIdentifier.parse("amina@example.com")).isEmpty());
            auth.register("amina@example.com", PASSWORD); // the contact may be used again
        }

        @Test
        void signingInWithinTheThirtyDaysKeepsTheAccount() {
            UserId amina = student("amina@example.com");
            fx.profiles.requestAccountDeletion(new Actor(amina, Role.STUDENT));

            fx.clock.advance(Duration.ofDays(10));
            auth.signIn("amina@example.com", PASSWORD);
            fx.clock.advance(Duration.ofDays(25));
            fx.retention.apply();

            assertEquals(AccountStatus.ACTIVE, fx.accounts.findById(amina).orElseThrow().status());
            assertEquals(List.of(), erased());
        }
    }

    @Nested
    class UnusedAccounts {

        @Test
        void aStudentIsWarnedOnceAMonthBeforeTwoYearsWithoutSigningInAndThenErased() {
            UserId amina = student("amina@example.com");

            fx.clock.advance(Duration.ofDays(700).minusMinutes(1));
            fx.retention.apply();
            assertEquals(List.of(), fx.sentMessages);

            fx.clock.advance(Duration.ofMinutes(2));
            fx.retention.apply();
            fx.retention.apply();
            assertEquals(1, fx.sentMessages.size(), "warned once, however often the check runs");
            assertTrue(fx.sentMessages.getFirst().startsWith("amina@example.com <- "));
            assertTrue(fx.sentMessages.getFirst().contains("sign in"));

            fx.clock.advance(Duration.ofDays(30));
            fx.retention.apply();
            assertFalse(exists(amina));
            assertEquals(1, erased().size());
        }

        @Test
        void signingInStartsTheTwoYearsAgain() {
            UserId amina = student("amina@example.com");

            fx.clock.advance(Duration.ofDays(720));
            auth.signIn("amina@example.com", PASSWORD);
            fx.clock.advance(Duration.ofDays(720));
            fx.retention.apply();

            assertTrue(exists(amina));
            assertEquals(List.of(), erased());
        }

        /** Staff are never erased for being away, so the platform cannot lose its administrators. */
        @Test
        void staffAccountsAreKept() {
            UserId teacher = student("teacher@example.com");
            UserAccount account = fx.accounts.findById(teacher).orElseThrow();
            account.assignRole(Role.CONTENT_CREATOR);
            fx.accounts.save(account);

            fx.clock.advance(Duration.ofDays(1000));
            fx.retention.apply();

            assertTrue(exists(teacher));
            assertEquals(List.of(), fx.sentMessages);
        }
    }
}
