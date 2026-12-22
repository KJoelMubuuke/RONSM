package com.learningplatform.bootstrap.storage;

import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.PasswordHash;
import com.learningplatform.accounts.domain.PasswordResetToken;
import com.learningplatform.accounts.domain.Session;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.accounts.infrastructure.JdbcFailedSignInRepository;
import com.learningplatform.accounts.infrastructure.JdbcPasswordResetTokenRepository;
import com.learningplatform.accounts.infrastructure.JdbcSessionRepository;
import com.learningplatform.accounts.infrastructure.JdbcUserAccountRepository;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Accounts, sessions and reset codes in PostgreSQL (SRS 4, 6.1, 7.3, FR-001 to FR-008). */
class PostgresAccountsStorageTest {

    private static final Instant NOW = Instant.parse("2026-02-01T09:00:00Z");

    private final JdbcUserAccountRepository accounts = new JdbcUserAccountRepository(TestDatabase.jdbc());

    @BeforeEach
    void startEmpty() {
        TestDatabase.reset();
    }

    private UserAccount account(String contact) {
        return new UserAccount(UserId.generate(), ContactIdentifier.parse(contact), new PasswordHash("hash"), Role.STUDENT, NOW);
    }

    private UserAccount savedAccount() {
        UserAccount account = account("amina@example.com");
        accounts.save(account);
        return account;
    }

    /** A-11, A-50: what the daily check looks for, and erasing an account with its sessions and reset codes. */
    @Nested
    class Retention {

        private final JdbcSessionRepository sessions = new JdbcSessionRepository(TestDatabase.jdbc());

        @Test
        void lastUseAndAnInactivityWarningComeBack() {
            UserAccount account = savedAccount();
            account.recordSignIn(NOW.plusSeconds(60));
            account.warnOfInactivity(NOW.plusSeconds(120));
            accounts.save(account);

            UserAccount found = accounts.findById(account.id()).orElseThrow();
            assertThat(found.lastActiveAt()).isEqualTo(NOW.plusSeconds(60));
            assertThat(found.inactivityWarnedAt()).contains(NOW.plusSeconds(120));
        }

        @Test
        void deletionsDueAndUnusedStudentAccountsAreFound() {
            UserAccount leaving = savedAccount();
            leaving.requestDeletion(NOW.plusSeconds(10));
            accounts.save(leaving);
            UserAccount away = account("+256700000002");
            accounts.save(away);
            UserAccount teacher = account("teacher@example.com");
            teacher.assignRole(Role.CONTENT_CREATOR);
            accounts.save(teacher);

            assertThat(accounts.findDeletionsRequestedBefore(NOW.plusSeconds(11))).extracting(UserAccount::id)
                    .containsExactly(leaving.id());
            assertThat(accounts.findDeletionsRequestedBefore(NOW.plusSeconds(10))).isEmpty();
            assertThat(accounts.findStudentsLastActiveBefore(NOW.plusSeconds(1))).extracting(UserAccount::id)
                    .containsExactlyInAnyOrder(leaving.id(), away.id());
            assertThat(accounts.findStudentsLastActiveBefore(NOW)).isEmpty();
        }

        @Test
        void erasingAnAccountTakesItsSessionsAndResetCodesWithIt() {
            UserAccount account = savedAccount();
            sessions.save(new Session("token-1", account.id(), NOW, NOW.plus(Duration.ofDays(30))));
            JdbcPasswordResetTokenRepository resetTokens = new JdbcPasswordResetTokenRepository(TestDatabase.jdbc());
            resetTokens.save(new PasswordResetToken("code-1", account.id(), NOW.plus(Duration.ofHours(1))));

            accounts.delete(account.id());

            assertThat(accounts.findById(account.id())).isEmpty();
            assertThat(sessions.findByToken("token-1")).isEmpty();
            assertThat(resetTokens.findByCode("code-1")).isEmpty();
        }
    }

    /** SRS 7.3, A-47. */
    @Nested
    class FailedSignIns {

        private final JdbcFailedSignInRepository failures = new JdbcFailedSignInRepository(TestDatabase.jdbc());
        private final ContactIdentifier amina = ContactIdentifier.parse("amina@example.com");
        private final ContactIdentifier brian = ContactIdentifier.parse("+256772123456");

        @Test
        void aContactsFailuresAreGivenOldestFirstFromAMoment() {
            failures.add(amina, NOW.plusSeconds(20));
            failures.add(amina, NOW.plusSeconds(10));
            failures.add(amina, NOW.minusSeconds(1));
            failures.add(brian, NOW.plusSeconds(5));

            assertThat(failures.after(amina, NOW)).containsExactly(NOW.plusSeconds(10), NOW.plusSeconds(20));
        }

        @Test
        void signingInForgetsOnlyThatContactsFailures() {
            failures.add(amina, NOW);
            failures.add(brian, NOW);

            failures.forget(amina);

            assertThat(failures.after(amina, NOW.minusSeconds(1))).isEmpty();
            assertThat(failures.after(brian, NOW.minusSeconds(1))).hasSize(1);
        }

        @Test
        void oldFailuresOfEveryoneAreRemovedSoTheTableStaysSmall() {
            failures.add(amina, NOW.minusSeconds(100));
            failures.add(brian, NOW);

            failures.forgetUntil(NOW.minusSeconds(100));

            assertThat(failures.after(amina, Instant.EPOCH)).isEmpty();
            assertThat(failures.after(brian, Instant.EPOCH)).hasSize(1);
        }
    }

    @Nested
    class UserAccounts {

        @Test
        void aNewAccountComesBackWithEveryField() {
            UserAccount account = account("amina@example.com");

            accounts.save(account);

            assertThat(accounts.findById(account.id())).get().usingRecursiveComparison().isEqualTo(account);
        }

        /** FR-004 to FR-006. */
        @Test
        void aFullProfileIsKept() {
            UserAccount account = account("+256772123456");
            accounts.save(account);

            account.changeDisplayName("Amina");
            account.selectEducationLevel(EducationLevelId.generate());
            account.selectPreferredSubjects(Set.of(SubjectId.generate(), SubjectId.generate()));
            account.changePassword(new PasswordHash("new-hash"));
            account.assignRole(Role.CONTENT_CREATOR);
            accounts.save(account);

            assertThat(accounts.findById(account.id())).get().usingRecursiveComparison().isEqualTo(account);
            assertThat(accounts.findAll()).hasSize(1);
        }

        @Test
        void clearingThePreferredSubjectsIsKept() {
            UserAccount account = account("amina@example.com");
            account.selectPreferredSubjects(Set.of(SubjectId.generate()));
            accounts.save(account);

            account.selectPreferredSubjects(Set.of());
            accounts.save(account);

            assertThat(accounts.findById(account.id())).get().extracting(UserAccount::preferredSubjects).isEqualTo(Set.of());
        }

        /** FR-008 + assumption A-11. */
        @Test
        void aDeletionRequestIsKept() {
            UserAccount account = savedAccount();

            account.requestDeletion(NOW.plusSeconds(60));
            accounts.save(account);

            assertThat(accounts.findById(account.id())).get().usingRecursiveComparison().isEqualTo(account);
        }

        /** FR-001: sign in with an email address or a phone number. */
        @Test
        void anAccountIsFoundByItsEmailOrPhoneNumber() {
            UserAccount byEmail = account("amina@example.com");
            UserAccount byPhone = account("+256772123456");
            accounts.save(byEmail);
            accounts.save(byPhone);

            assertThat(accounts.findByContact(ContactIdentifier.parse("Amina@Example.com"))).get()
                    .usingRecursiveComparison().isEqualTo(byEmail);
            assertThat(accounts.findByContact(ContactIdentifier.parse("+256 772-123456"))).get()
                    .usingRecursiveComparison().isEqualTo(byPhone);
            assertThat(accounts.findByContact(ContactIdentifier.parse("someone@example.com"))).isEmpty();
            assertThat(accounts.findAll()).usingRecursiveFieldByFieldElementComparator().containsExactlyInAnyOrder(byEmail, byPhone);
        }

        /** Assumption A-13: the same address is always one account, even if two sign-ups race. */
        @Test
        void aContactBelongsToOneAccountOnly() {
            accounts.save(account("amina@example.com"));

            assertThatThrownBy(() -> accounts.save(account("amina@example.com")))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        void anUnknownIdFindsNothing() {
            assertThat(accounts.findById(UserId.generate())).isEmpty();
        }
    }

    /** SRS 7.3, FR-002, FR-007. */
    @Nested
    class Sessions {

        private final JdbcSessionRepository sessions = new JdbcSessionRepository(TestDatabase.jdbc());

        @Test
        void aSessionComesBackWithEveryField() {
            Session session = new Session("token-1", savedAccount().id(), NOW, NOW.plus(Duration.ofDays(30)));

            sessions.save(session);

            assertThat(sessions.findByToken("token-1")).get().usingRecursiveComparison().isEqualTo(session);
        }

        @Test
        void signingOutIsKept() {
            Session session = new Session("token-1", savedAccount().id(), NOW, NOW.plus(Duration.ofDays(30)));
            sessions.save(session);

            session.revoke(NOW.plusSeconds(60));
            sessions.save(session);

            assertThat(sessions.findByToken("token-1")).get().usingRecursiveComparison().isEqualTo(session);
            assertThat(sessions.findByToken("token-1").orElseThrow().isActiveAt(NOW.plusSeconds(61))).isFalse();
        }

        @Test
        void sessionsAreFoundByUser() {
            UserId amina = savedAccount().id();
            UserAccount other = account("+256772123456");
            accounts.save(other);
            Session phone = new Session("token-1", amina, NOW, NOW.plus(Duration.ofDays(30)));
            Session laptop = new Session("token-2", amina, NOW, NOW.plus(Duration.ofDays(30)));
            sessions.save(phone);
            sessions.save(laptop);
            sessions.save(new Session("token-3", other.id(), NOW, NOW.plus(Duration.ofDays(30))));

            assertThat(sessions.findByUser(amina)).usingRecursiveFieldByFieldElementComparator().containsExactlyInAnyOrder(phone, laptop);
        }

        @Test
        void anUnknownTokenFindsNothing() {
            assertThat(sessions.findByToken("no-such-token")).isEmpty();
        }
    }

    /** FR-003 + assumption A-10. */
    @Nested
    class PasswordResetTokens {

        private final JdbcPasswordResetTokenRepository resetTokens = new JdbcPasswordResetTokenRepository(TestDatabase.jdbc());

        @Test
        void aResetCodeComesBackAndItsUseIsKept() {
            PasswordResetToken token = new PasswordResetToken("code-1", savedAccount().id(), NOW.plus(Duration.ofHours(1)));
            resetTokens.save(token);
            assertThat(resetTokens.findByCode("code-1")).get().usingRecursiveComparison().isEqualTo(token);

            token.markUsed(NOW.plusSeconds(60));
            resetTokens.save(token);

            assertThat(resetTokens.findByCode("code-1")).get().usingRecursiveComparison().isEqualTo(token);
            assertThat(resetTokens.findByCode("code-1").orElseThrow().isUsableAt(NOW.plusSeconds(61))).isFalse();
        }

        /** A-49: the codes still valid after a moment, to count those sent within the last hour. */
        @Test
        void theCodesOfAnAccountAreCountedByWhenTheyExpire() {
            UserAccount account = savedAccount();
            resetTokens.save(new PasswordResetToken("early", account.id(), NOW.plus(Duration.ofMinutes(10))));
            resetTokens.save(new PasswordResetToken("late", account.id(), NOW.plus(Duration.ofMinutes(50))));
            UserAccount other = account("brian@example.com");
            accounts.save(other);
            resetTokens.save(new PasswordResetToken("other", other.id(), NOW.plus(Duration.ofMinutes(50))));

            assertThat(resetTokens.countExpiringAfter(account.id(), NOW)).isEqualTo(2);
            assertThat(resetTokens.countExpiringAfter(account.id(), NOW.plus(Duration.ofMinutes(30)))).isEqualTo(1);
        }

        @Test
        void anUnknownCodeFindsNothing() {
            assertThat(resetTokens.findByCode("no-such-code")).isEmpty();
        }
    }
}
