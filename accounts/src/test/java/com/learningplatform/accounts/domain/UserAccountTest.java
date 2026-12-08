package com.learningplatform.accounts.domain;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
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
        assertTrue(account.canSignIn());
    }

    /** FR-008 + assumption A-11: once deletion is requested the account can no longer be used. */
    @Test
    void requestingDeletionStopsTheAccountFromSigningIn() {
        UserAccount account = newStudent();

        account.requestDeletion(NOW);

        assertEquals(AccountStatus.DELETION_REQUESTED, account.status());
        assertFalse(account.canSignIn());
        assertEquals(NOW, account.deletionRequestedAt().orElseThrow());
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
}
