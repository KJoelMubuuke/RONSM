package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.accounts.infrastructure.InMemoryFailedSignInRepository;
import com.learningplatform.accounts.infrastructure.InMemoryPasswordResetTokenRepository;
import com.learningplatform.accounts.infrastructure.InMemorySessionRepository;
import com.learningplatform.accounts.infrastructure.InMemoryUserAccountRepository;
import com.learningplatform.accounts.infrastructure.Pbkdf2PasswordHasher;
import com.learningplatform.curriculum.api.CurriculumCatalog;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.curriculum.api.TopicId;
import com.learningplatform.sharedkernel.AuditEntry;
import com.learningplatform.sharedkernel.DomainEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** Wires the accounts module with real in-memory adapters and simple test doubles for its ports. */
final class AccountsFixture {

    final MutableClock clock = new MutableClock(Instant.parse("2026-02-01T09:00:00Z"));
    final InMemoryUserAccountRepository accounts = new InMemoryUserAccountRepository();
    final InMemorySessionRepository sessions = new InMemorySessionRepository();
    final List<DomainEvent> events = new ArrayList<>();
    final List<AuditEntry> audit = new ArrayList<>();
    final List<String> sentMessages = new ArrayList<>();
    final InMemoryFailedSignInRepository failedSignIns = new InMemoryFailedSignInRepository();
    final Set<EducationLevelId> knownLevels = new HashSet<>();
    final Set<SubjectId> knownSubjects = new HashSet<>();

    private final AtomicInteger tokenCounter = new AtomicInteger();

    /** Codes are predictable in tests: token-1, token-2, ... */
    String lastToken() {
        return "token-" + tokenCounter.get();
    }

    final CurriculumCatalog curriculum = new CurriculumCatalog() {
        @Override
        public boolean educationLevelExists(EducationLevelId id) {
            return knownLevels.contains(id);
        }

        @Override
        public boolean subjectExists(SubjectId id) {
            return knownSubjects.contains(id);
        }

        @Override
        public boolean topicBelongsToSubject(TopicId topic, SubjectId subject) {
            return false;
        }
    };

    final AuthenticationService authentication = authenticationWith(SecuritySettings.defaults());

    /** The accounts' use cases with other settings, on the same accounts, sessions and messages. */
    AuthenticationService authenticationWith(SecuritySettings settings) {
        return new AuthenticationService(
                accounts, sessions, new InMemoryPasswordResetTokenRepository(),
                new Pbkdf2PasswordHasher(1_000), // few iterations keep tests fast; production uses the default
                () -> "token-" + tokenCounter.incrementAndGet(),
                (to, text) -> sentMessages.add(to.value() + " <- " + text),
                events::add, settings,
                new SignInLimiter(failedSignIns, SignInLimit.defaults(), clock), clock);
    }

    final ProfileService profiles = new ProfileService(accounts, sessions, curriculum, audit::add, clock);

    final AccountRetention retention = new AccountRetention(accounts, failedSignIns,
            (to, text) -> sentMessages.add(to.value() + " <- " + text), events::add, clock);

    List<Class<?>> eventTypes() {
        return events.stream().<Class<?>>map(Object::getClass).toList();
    }

    static final Class<?> USER_REGISTERED = UserRegistered.class;
    static final Class<?> PASSWORD_CHANGED = PasswordChanged.class;
}
