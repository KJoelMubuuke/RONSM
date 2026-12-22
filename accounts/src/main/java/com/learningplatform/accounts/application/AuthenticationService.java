package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.PasswordChanged;
import com.learningplatform.accounts.api.UserRegistered;
import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.application.port.PasswordHasher;
import com.learningplatform.accounts.application.port.PasswordResetTokenRepository;
import com.learningplatform.accounts.application.port.SessionRepository;
import com.learningplatform.accounts.application.port.TokenGenerator;
import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.PasswordPolicy;
import com.learningplatform.accounts.domain.PasswordResetToken;
import com.learningplatform.accounts.domain.Session;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.ConflictException;
import com.learningplatform.sharedkernel.EventPublisher;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** Registration, sign-in, sessions, sign-out and password reset (FR-001, FR-002, FR-003, FR-007, SRS 7.3). */
public final class AuthenticationService {

    private static final String INVALID_CREDENTIALS = "Invalid contact or password";

    private final UserAccountRepository accounts;
    private final SessionRepository sessions;
    /** SRS 7.3, A-49: at most this many reset codes for one account within the window. */
    private static final int RESETS_PER_WINDOW = 3;
    private static final Duration RESET_WINDOW = Duration.ofHours(1);

    private final PasswordResetTokenRepository resetTokens;
    private final PasswordHasher hasher;
    private final TokenGenerator tokens;
    private final MessageSender messages;
    private final EventPublisher events;
    private final SecuritySettings settings;
    private final SignInLimiter limiter;
    private final Clock clock;

    public AuthenticationService(UserAccountRepository accounts, SessionRepository sessions,
                                 PasswordResetTokenRepository resetTokens, PasswordHasher hasher,
                                 TokenGenerator tokens, MessageSender messages, EventPublisher events,
                                 SecuritySettings settings, SignInLimiter limiter, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.sessions = Objects.requireNonNull(sessions);
        this.resetTokens = Objects.requireNonNull(resetTokens);
        this.hasher = Objects.requireNonNull(hasher);
        this.tokens = Objects.requireNonNull(tokens);
        this.messages = Objects.requireNonNull(messages);
        this.events = Objects.requireNonNull(events);
        this.settings = Objects.requireNonNull(settings);
        this.limiter = Objects.requireNonNull(limiter);
        this.clock = Objects.requireNonNull(clock);
    }

    /** FR-001. Self-registration always creates a student (assumption A-12). */
    public UserId register(String contact, String password) {
        return createAccount(contact, password, Role.STUDENT);
    }

    /** Creates the very first administrator when the system is set up (assumption A-12). */
    public UserId registerFirstAdministrator(String contact, String password) {
        boolean adminExists = accounts.findAll().stream().anyMatch(account -> account.role() == Role.ADMINISTRATOR);
        if (adminExists) {
            throw new ConflictException("An administrator already exists; ask them to assign the role");
        }
        return createAccount(contact, password, Role.ADMINISTRATOR);
    }

    /**
     * FR-002. Unknown contact and wrong password give the same answer, so accounts cannot be discovered. Too many wrong
     * passwords pause sign-in for that contact (SRS 7.3, A-47).
     */
    public SignedIn signIn(String contact, String password) {
        ContactIdentifier parsed = parsed(contact).orElseThrow(() -> new AccessDeniedException(INVALID_CREDENTIALS));
        limiter.requireAllowed(parsed);
        UserAccount account = accounts.findByContact(parsed)
                .filter(found -> hasher.matches(password, found.passwordHash()))
                .orElseThrow(() -> {
                    limiter.failed(parsed);
                    return new AccessDeniedException(INVALID_CREDENTIALS);
                });
        limiter.succeeded(parsed);
        Instant now = clock.instant();
        account.recordSignIn(now); // A-11: signing in within the 30 days cancels a deletion request
        accounts.save(account);
        Session session = new Session(tokens.newToken(), account.id(), now, now.plus(settings.sessionLifetime()));
        sessions.save(session);
        return new SignedIn(session.token(), account.id(), account.role(), session.expiresAt());
    }

    /** Turns a session token into the Actor that every other use case expects (FR-009). */
    public Actor authenticate(String token) {
        Instant now = clock.instant();
        return sessions.findByToken(token)
                .filter(session -> session.isActiveAt(now))
                .flatMap(session -> accounts.findById(session.user()))
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .map(account -> new Actor(account.id(), account.role()))
                .orElseThrow(() -> new AccessDeniedException("Session is invalid or expired; please sign in again"));
    }

    /** FR-007. Signing out an unknown or already ended session has no effect. */
    public void signOut(String token) {
        sessions.findByToken(token).ifPresent(session -> {
            session.revoke(clock.instant());
            sessions.save(session);
        });
    }

    /** FR-003. Sends a single-use code; says nothing about whether the contact exists (assumption A-10). */
    public void requestPasswordReset(String contact) {
        ContactIdentifier parsed = ContactIdentifier.parse(contact);
        accounts.findByContact(parsed).filter(account -> account.status() == AccountStatus.ACTIVE).ifPresent(account -> {
            Instant expiresAt = clock.instant().plus(settings.resetCodeLifetime());
            if (resetTokens.countExpiringAfter(account.id(), expiresAt.minus(RESET_WINDOW)) >= RESETS_PER_WINDOW) {
                return; // A-49: the same answer as ever, so the limit reveals nothing either
            }
            PasswordResetToken token = new PasswordResetToken(tokens.newToken(), account.id(), expiresAt);
            resetTokens.save(token);
            messages.send(parsed, resetMessage(token.code()));
        });
    }

    /** A-49: the code, and a link to the web app's reset page with the code filled in when that page is known. */
    private String resetMessage(String code) {
        return "Your password reset code is " + code + ". It expires in " + settings.resetCodeLifetime().toMinutes()
                + " minutes."
                + settings.resetPage().map(page -> "\n\nOpen this link to choose a new password: " + page + "?code=" + code)
                        .orElse("")
                + "\n\nIf you did not ask for this, ignore this message: your password stays the same.";
    }

    /** FR-003. Ends every existing session and announces an account-security event (SRS 6.9). */
    public void resetPassword(String code, String newPassword) {
        Instant now = clock.instant();
        PasswordResetToken token = resetTokens.findByCode(code)
                .filter(found -> found.isUsableAt(now))
                .orElseThrow(() -> new AccessDeniedException("Reset code is invalid or expired"));
        PasswordPolicy.requireAcceptable(newPassword);
        UserAccount account = accounts.findById(token.user())
                .orElseThrow(() -> new AccessDeniedException("Reset code is invalid or expired"));

        account.changePassword(hasher.hash(newPassword));
        token.markUsed(now);
        accounts.save(account);
        resetTokens.save(token);
        endAllSessions(account.id(), now);
        events.publish(new PasswordChanged(account.id(), now));
    }

    /**
     * SRS 7.3, 16.3, A-40: a signed-in user changes their password by giving the current one. Every session ends,
     * this one too, and the change is announced (SRS 6.9).
     */
    public void changePassword(Actor actor, String currentPassword, String newPassword) {
        UserAccount account = accounts.findById(actor.userId())
                .orElseThrow(() -> new AccessDeniedException("No account for this session"));
        if (currentPassword == null || !hasher.matches(currentPassword, account.passwordHash())) {
            throw new IllegalArgumentException("The current password is not correct");
        }
        PasswordPolicy.requireAcceptable(newPassword);
        Instant now = clock.instant();
        account.changePassword(hasher.hash(newPassword));
        accounts.save(account);
        endAllSessions(account.id(), now);
        events.publish(new PasswordChanged(account.id(), now));
    }

    private UserId createAccount(String contact, String password, Role role) {
        ContactIdentifier parsed = ContactIdentifier.parse(contact);
        PasswordPolicy.requireAcceptable(password);
        if (accounts.findByContact(parsed).isPresent()) {
            throw new ConflictException("An account already uses " + parsed.value());
        }
        Instant now = clock.instant();
        UserAccount account = new UserAccount(UserId.generate(), parsed, hasher.hash(password), role, now);
        accounts.save(account);
        events.publish(new UserRegistered(account.id(), now));
        return account.id();
    }

    /** Empty for text that is no email address or phone number, which no account can have. */
    private static Optional<ContactIdentifier> parsed(String contact) {
        try {
            return Optional.of(ContactIdentifier.parse(contact));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    private void endAllSessions(UserId user, Instant now) {
        for (Session session : sessions.findByUser(user)) {
            session.revoke(now);
            sessions.save(session);
        }
    }
}
