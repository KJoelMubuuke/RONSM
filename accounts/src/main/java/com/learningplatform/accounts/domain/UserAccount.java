package com.learningplatform.accounts.domain;

import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A registered user (SRS 4, 6.1) with their profile: display name, education level and preferred
 * subjects (FR-004 to FR-006, "UserProfiles" in SRS 10.1).
 */
public final class UserAccount {

    private final UserId id;
    private final ContactIdentifier contact;
    private final Instant registeredAt;
    private PasswordHash passwordHash;
    private Role role;
    private AccountStatus status = AccountStatus.ACTIVE;
    private String displayName;
    private EducationLevelId educationLevel;
    private Set<SubjectId> preferredSubjects = Set.of();
    private Instant deletionRequestedAt;
    private Instant lastActiveAt;
    private Instant inactivityWarnedAt;

    public UserAccount(UserId id, ContactIdentifier contact, PasswordHash passwordHash, Role role, Instant registeredAt) {
        this.id = Objects.requireNonNull(id, "Account id must not be null");
        this.contact = Objects.requireNonNull(contact, "Account contact must not be null");
        this.passwordHash = Objects.requireNonNull(passwordHash, "Account password must not be null");
        this.role = Objects.requireNonNull(role, "Account role must not be null");
        this.registeredAt = Objects.requireNonNull(registeredAt, "Registration time must not be null");
        this.lastActiveAt = registeredAt;
    }

    /**
     * Rebuilds an account read back from storage (SRS 7.3). A deletion time is given exactly when deletion
     * was requested (FR-008), so a stored account can never come back half-deleted. The last sign-in and any
     * inactivity warning come back too (A-50).
     */
    public static UserAccount restore(UserId id, ContactIdentifier contact, PasswordHash passwordHash, Role role,
                                      Instant registeredAt, AccountStatus status, Optional<String> displayName,
                                      Optional<EducationLevelId> educationLevel, Set<SubjectId> preferredSubjects,
                                      Optional<Instant> deletionRequestedAt, Instant lastActiveAt,
                                      Optional<Instant> inactivityWarnedAt) {
        Objects.requireNonNull(status, "Account status must not be null");
        if ((status == AccountStatus.DELETION_REQUESTED) != deletionRequestedAt.isPresent()) {
            throw new IllegalArgumentException("An account has a deletion time exactly when its deletion was requested");
        }
        UserAccount account = new UserAccount(id, contact, passwordHash, role, registeredAt);
        account.status = status;
        account.displayName = displayName.orElse(null);
        account.educationLevel = educationLevel.orElse(null);
        account.preferredSubjects = Set.copyOf(preferredSubjects);
        account.deletionRequestedAt = deletionRequestedAt.orElse(null);
        account.lastActiveAt = Objects.requireNonNull(lastActiveAt, "Last use must not be null");
        account.inactivityWarnedAt = inactivityWarnedAt.orElse(null);
        return account;
    }

    /**
     * A successful sign-in (A-11, A-50): it cancels a pending deletion, restarts the two years an unused student
     * account is kept, and clears any warning about them.
     */
    public void recordSignIn(Instant now) {
        this.lastActiveAt = Objects.requireNonNull(now);
        this.status = AccountStatus.ACTIVE;
        this.deletionRequestedAt = null;
        this.inactivityWarnedAt = null;
    }

    /** A-50: the student has been told the unused account will be deleted. */
    public void warnOfInactivity(Instant now) {
        this.inactivityWarnedAt = Objects.requireNonNull(now);
    }

    /**
     * Allowed while the account awaits deletion too, so its owner can reset a forgotten password, sign in and keep
     * the account (A-11).
     */
    public void changePassword(PasswordHash newHash) {
        this.passwordHash = Objects.requireNonNull(newHash);
    }

    public void assignRole(Role newRole) {
        requireActive();
        this.role = Objects.requireNonNull(newRole);
    }

    public void changeDisplayName(String newName) {
        requireActive();
        Objects.requireNonNull(newName, "Display name must not be null");
        if (newName.isBlank()) {
            throw new IllegalArgumentException("Display name must not be blank");
        }
        this.displayName = newName.strip();
    }

    public void selectEducationLevel(EducationLevelId level) {
        requireActive();
        this.educationLevel = Objects.requireNonNull(level);
    }

    public void selectPreferredSubjects(Set<SubjectId> subjects) {
        requireActive();
        this.preferredSubjects = Set.copyOf(subjects);
    }

    public void requestDeletion(Instant now) {
        requireActive();
        this.status = AccountStatus.DELETION_REQUESTED;
        this.deletionRequestedAt = Objects.requireNonNull(now);
    }

    private void requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Account %s is %s and can no longer be changed".formatted(id.value(), status));
        }
    }

    public UserId id() {
        return id;
    }

    public ContactIdentifier contact() {
        return contact;
    }

    public PasswordHash passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    public AccountStatus status() {
        return status;
    }

    public Instant registeredAt() {
        return registeredAt;
    }

    public Optional<String> displayName() {
        return Optional.ofNullable(displayName);
    }

    public Optional<EducationLevelId> educationLevel() {
        return Optional.ofNullable(educationLevel);
    }

    public Set<SubjectId> preferredSubjects() {
        return preferredSubjects;
    }

    public Optional<Instant> deletionRequestedAt() {
        return Optional.ofNullable(deletionRequestedAt);
    }

    public Instant lastActiveAt() {
        return lastActiveAt;
    }

    public Optional<Instant> inactivityWarnedAt() {
        return Optional.ofNullable(inactivityWarnedAt);
    }
}
