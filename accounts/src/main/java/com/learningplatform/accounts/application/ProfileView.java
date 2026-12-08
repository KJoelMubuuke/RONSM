package com.learningplatform.accounts.application;

import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.util.Optional;
import java.util.Set;

/** Read-only copy of an account for "My Account" (SRS 2.2) and the admin user list. */
public record ProfileView(UserId userId, String contact, Role role, AccountStatus status,
                          Optional<String> displayName, Optional<EducationLevelId> educationLevel,
                          Set<SubjectId> preferredSubjects) {

    static ProfileView of(UserAccount account) {
        return new ProfileView(account.id(), account.contact().value(), account.role(), account.status(),
                account.displayName(), account.educationLevel(), account.preferredSubjects());
    }
}
