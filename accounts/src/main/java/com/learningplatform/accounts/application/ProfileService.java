package com.learningplatform.accounts.application;

import com.learningplatform.accounts.application.port.SessionRepository;
import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.Session;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.curriculum.api.CurriculumCatalog;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.AuditTrail;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** "My Account" and user administration (FR-004, FR-005, FR-006, FR-008, FR-009, SRS 4.3). */
public final class ProfileService {

    private final UserAccountRepository accounts;
    private final SessionRepository sessions;
    private final CurriculumCatalog curriculum;
    private final AuditTrail audit;
    private final Clock clock;

    public ProfileService(UserAccountRepository accounts, SessionRepository sessions, CurriculumCatalog curriculum,
                          AuditTrail audit, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.curriculum = Objects.requireNonNull(curriculum);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    public ProfileView profileOf(Actor actor) {
        return ProfileView.of(own(actor));
    }

    /** FR-009, SRS 14.1: an administrator looks up any user, for example the student who made a payment (FR-068). */
    public ProfileView profileOf(Actor actor, UserId user) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return ProfileView.of(accounts.findById(user).orElseThrow(() -> new NotFoundException("No user " + user.value())));
    }

    /** FR-004. */
    public void changeDisplayName(Actor actor, String displayName) {
        UserAccount account = own(actor);
        account.changeDisplayName(displayName);
        accounts.save(account);
    }

    /** FR-005: only levels the curriculum offers. */
    public void selectEducationLevel(Actor actor, EducationLevelId level) {
        if (!curriculum.educationLevelExists(level)) {
            throw new NotFoundException("No education level " + level.value());
        }
        UserAccount account = own(actor);
        account.selectEducationLevel(level);
        accounts.save(account);
    }

    /** FR-006: every chosen subject must exist; otherwise nothing changes. */
    public void selectPreferredSubjects(Actor actor, Set<SubjectId> subjects) {
        for (SubjectId subject : subjects) {
            if (!curriculum.subjectExists(subject)) {
                throw new NotFoundException("No subject " + subject.value());
            }
        }
        UserAccount account = own(actor);
        account.selectPreferredSubjects(subjects);
        accounts.save(account);
    }

    /** FR-008 + assumption A-11: the account stops working at once; erasure is handled by administrators. */
    public void requestAccountDeletion(Actor actor) {
        Instant now = clock.instant();
        UserAccount account = own(actor);
        account.requestDeletion(now);
        accounts.save(account);
        for (Session session : sessions.findByUser(account.id())) {
            session.revoke(now);
            sessions.save(session);
        }
    }

    /** FR-009, SRS 14.1: every user, sorted by contact, for the administrators' user management. */
    public List<ProfileView> users(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return accounts.findAll().stream().map(ProfileView::of).sorted(Comparator.comparing(ProfileView::contact)).toList();
    }

    public List<ProfileView> pendingDeletionRequests(Actor actor) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        return accounts.findAll().stream()
                .filter(account -> account.status() == AccountStatus.DELETION_REQUESTED)
                .map(ProfileView::of)
                .toList();
    }

    /** FR-009, SRS 4.3: administrators manage roles. Takes effect at the user's next authenticated request. */
    public void assignRole(Actor actor, UserId user, Role role) {
        actor.requireAnyOf(Role.ADMINISTRATOR);
        UserAccount account = accounts.findById(user).orElseThrow(() -> new NotFoundException("No user " + user.value()));
        account.assignRole(role);
        accounts.save(account);
        audit.record(new AuditEntry(actor.userId(), "ASSIGN_ROLE", user.value() + " -> " + role, clock.instant()));
    }

    private UserAccount own(Actor actor) {
        return accounts.findById(actor.userId())
                .orElseThrow(() -> new NotFoundException("No account for " + actor.userId().value()));
    }
}
