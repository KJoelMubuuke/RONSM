package com.learningplatform.accounts.domain;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserAccountTest {

    private static final Instant NOW = Instant.parse("2026-02-01T09:00:00Z");

    private static UserAccount newStudent() {
        return new UserAccount(UserId.generate(), ContactIdentifier.parse("amina@example.com"),
                new PasswordHash("hash"), Role.STUDENT, NOW);
    }

    @Test
    void aNewAccountIsActiveAndCanSignIn() {
        UserAccount account = newStudent();

        assertEquals(AccountStatus.ACTIVE, account.status());
        assertEquals(NOW, account.lastActiveAt(), "a new account counts as used on the day it is made (A-50)");
    }

    /** FR-008 + assumption A-11: deletion waits 30 days, and signing in before then keeps the account. */
    @Test
    void signingInAfterADeletionRequestKeepsTheAccount() {
        UserAccount account = newStudent();
        account.requestDeletion(NOW);
        assertEquals(AccountStatus.DELETION_REQUESTED, account.status());
        assertEquals(NOW, account.deletionRequestedAt().orElseThrow());

        account.recordSignIn(NOW.plusSeconds(60));

        assertEquals(AccountStatus.ACTIVE, account.status());
        assertEquals(Optional.empty(), account.deletionRequestedAt());
        assertEquals(NOW.plusSeconds(60), account.lastActiveAt());
    }

    /** A-50: a warning that an unused account will be deleted lasts until the next sign-in. */
    @Test
    void signingInClearsAnInactivityWarning() {
        UserAccount account = newStudent();

        account.warnOfInactivity(NOW);
        assertEquals(Optional.of(NOW), account.inactivityWarnedAt());

        account.recordSignIn(NOW.plusSeconds(60));
        assertEquals(Optional.empty(), account.inactivityWarnedAt());
    }

    @Test
    void deletionCanOnlyBeRequestedOnce() {
        UserAccount account = newStudent();
        account.requestDeletion(NOW);

        assertThrows(IllegalStateException.class, () -> account.requestDeletion(NOW));
    }

    @Test
    void anAccountPendingDeletionCannotBeChanged() {
        UserAccount account = newStudent();
        account.requestDeletion(NOW);

        assertThrows(IllegalStateException.class, () -> account.changeDisplayName("Amina"));
        assertThrows(IllegalStateException.class, () -> account.assignRole(Role.CONTENT_CREATOR));
    }

    /** A-11: the owner of an account awaiting deletion can still reset a forgotten password, sign in and keep it. */
    @Test
    void thePasswordOfAnAccountAwaitingDeletionCanStillBeReset() {
        UserAccount account = newStudent();
        account.requestDeletion(NOW);
        PasswordHash newHash = new PasswordHash("new-hash");

        account.changePassword(newHash);

        assertEquals(newHash, account.passwordHash());
        assertEquals(AccountStatus.DELETION_REQUESTED, account.status(), "only signing in cancels the deletion");
    }

    /** FR-004. */
    @Test
    void aDisplayNameMustNotBeBlank() {
        UserAccount account = newStudent();

        assertThrows(IllegalArgumentException.class, () -> account.changeDisplayName("  "));
        assertTrue(account.displayName().isEmpty());
    }

    /** FR-006: the chosen subjects are kept as a copy, so later changes to the caller's set have no effect. */
    @Test
    void preferredSubjectsAreCopied() {
        UserAccount account = newStudent();
        SubjectId physics = SubjectId.generate();
        Set<SubjectId> chosen = new java.util.HashSet<>(Set.of(physics));

        account.selectPreferredSubjects(chosen);
        chosen.clear();

        assertEquals(Set.of(physics), account.preferredSubjects());
    }

    /** SRS 7.3: an account read back from storage keeps its whole profile (FR-004 to FR-006). */
    @Test
    void aStoredAccountIsRestoredWithItsProfile() {
        UserId id = UserId.generate();
        EducationLevelId s4 = EducationLevelId.generate();
        SubjectId physics = SubjectId.generate();

        UserAccount account = UserAccount.restore(id, ContactIdentifier.parse("+256772123456"), new PasswordHash("hash"),
                Role.CONTENT_CREATOR, NOW, AccountStatus.ACTIVE, Optional.of("Amina"), Optional.of(s4), Set.of(physics),
                Optional.empty(), NOW.plusSeconds(5), Optional.of(NOW.plusSeconds(9)));

        assertEquals(id, account.id());
        assertEquals(ContactIdentifier.parse("+256772123456"), account.contact());
        assertEquals(new PasswordHash("hash"), account.passwordHash());
        assertEquals(Role.CONTENT_CREATOR, account.role());
        assertEquals(NOW, account.registeredAt());
        assertEquals(Optional.of("Amina"), account.displayName());
        assertEquals(Optional.of(s4), account.educationLevel());
        assertEquals(Set.of(physics), account.preferredSubjects());
        assertEquals(NOW.plusSeconds(5), account.lastActiveAt());
        assertEquals(Optional.of(NOW.plusSeconds(9)), account.inactivityWarnedAt());
    }

    /** FR-008 + assumption A-11: a pending deletion survives a restart. */
    @Test
    void aRestoredAccountStillAwaitsItsDeletion() {
        UserAccount account = UserAccount.restore(UserId.generate(), ContactIdentifier.parse("amina@example.com"),
                new PasswordHash("hash"), Role.STUDENT, NOW, AccountStatus.DELETION_REQUESTED, Optional.empty(),
                Optional.empty(), Set.of(), Optional.of(NOW.plusSeconds(60)), NOW, Optional.empty());

        assertEquals(AccountStatus.DELETION_REQUESTED, account.status());
        assertEquals(Optional.of(NOW.plusSeconds(60)), account.deletionRequestedAt());
    }

    @Test
    void aDeletionTimeIsRestoredExactlyWhenDeletionWasRequested() {
        assertThrows(IllegalArgumentException.class, () -> UserAccount.restore(UserId.generate(),
                ContactIdentifier.parse("amina@example.com"), new PasswordHash("hash"), Role.STUDENT, NOW,
                AccountStatus.DELETION_REQUESTED, Optional.empty(), Optional.empty(), Set.of(), Optional.empty(), NOW,
                Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> UserAccount.restore(UserId.generate(),
                ContactIdentifier.parse("amina@example.com"), new PasswordHash("hash"), Role.STUDENT, NOW,
                AccountStatus.ACTIVE, Optional.empty(), Optional.empty(), Set.of(), Optional.of(NOW), NOW, Optional.empty()));
    }
}
