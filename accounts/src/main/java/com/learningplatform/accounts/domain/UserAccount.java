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

    public UserAccount(UserId id, ContactIdentifier contact, PasswordHash passwordHash, Role role, Instant registeredAt) {
        this.id = Objects.requireNonNull(id, "Account id must not be null");
        this.contact = Objects.requireNonNull(contact, "Account contact must not be null");
        this.passwordHash = Objects.requireNonNull(passwordHash, "Account password must not be null");
        this.role = Objects.requireNonNull(role, "Account role must not be null");
        this.registeredAt = Objects.requireNonNull(registeredAt, "Registration time must not be null");
    }

    /**
     * Rebuilds an account read back from storage (SRS 7.3). A deletion time is given exactly when deletion
     * was requested (FR-008), so a stored account can never come back half-deleted.
     */
    public static UserAccount restore(UserId id, ContactIdentifier contact, PasswordHash passwordHash, Role role,
                                      Instant registeredAt, AccountStatus status, Optional<String> displayName,
                                      Optional<EducationLevelId> educationLevel, Set<SubjectId> preferredSubjects,
                                      Optional<Instant> deletionRequestedAt) {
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
        return account;
    }

    public boolean canSignIn() {
        return status == AccountStatus.ACTIVE;
    }

    public void changePassword(PasswordHash newHash) {
        requireActive();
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
}
