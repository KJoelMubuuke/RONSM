package com.learningplatform.accounts.application;

import com.learningplatform.accounts.api.AccountErased;
import com.learningplatform.accounts.application.port.FailedSignInRepository;
import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.application.port.UserAccountRepository;
import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.accounts.domain.UserAccount;
import com.learningplatform.sharedkernel.EventPublisher;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * How long accounts are kept (SRS 16.3), run on a timer:
 * <ul>
 *   <li>A-11: an account is erased 30 days after its owner asked for it to be deleted, unless they sign in first;</li>
 *   <li>A-50: a student account is erased after two years without signing in, and its owner is warned 30 days
 *   before; nobody is erased without that warning having gone out at least 30 days earlier. Staff accounts are
 *   never erased for being away.</li>
 * </ul>
 * Erasing announces {@link AccountErased} before the account goes, so if anything fails the next run tries again.
 */
public final class AccountRetention {

    static final Duration GRACE_PERIOD = Duration.ofDays(30);
    static final Duration INACTIVITY_LIMIT = Duration.ofDays(730);
    static final Duration WARNING_BEFORE = Duration.ofDays(30);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy").withZone(ZoneOffset.UTC);

    private final UserAccountRepository accounts;
    private final FailedSignInRepository failedSignIns;
    private final MessageSender messages;
    private final EventPublisher events;
    private final Clock clock;

    public AccountRetention(UserAccountRepository accounts, FailedSignInRepository failedSignIns,
                            MessageSender messages, EventPublisher events, Clock clock) {
        this.accounts = Objects.requireNonNull(accounts);
        this.failedSignIns = Objects.requireNonNull(failedSignIns);
        this.messages = Objects.requireNonNull(messages);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    public void apply() {
        Instant now = clock.instant();
        accounts.findDeletionsRequestedBefore(now.minus(GRACE_PERIOD)).forEach(account -> erase(account, now));
        accounts.findStudentsLastActiveBefore(now.minus(INACTIVITY_LIMIT)).stream()
                .filter(account -> account.inactivityWarnedAt().filter(warned -> !warned.isAfter(now.minus(WARNING_BEFORE))).isPresent())
                .forEach(account -> erase(account, now));
        accounts.findStudentsLastActiveBefore(now.minus(INACTIVITY_LIMIT).plus(WARNING_BEFORE)).stream()
                .filter(account -> account.status() == AccountStatus.ACTIVE && account.inactivityWarnedAt().isEmpty())
                .forEach(account -> warn(account, now));
    }

    private void erase(UserAccount account, Instant now) {
        events.publish(new AccountErased(account.id(), now));
        failedSignIns.forget(account.contact());
        accounts.delete(account.id());
    }

    private void warn(UserAccount account, Instant now) {
        String lastDay = DAY.format(now.plus(WARNING_BEFORE));
        messages.send(account.contact(), """
                Your RONSM account has not been used for almost two years. To keep it, sign in before %s. \
                After that day, the account and everything in it (your progress, saved items and the guides you \
                bought) will be deleted.""".formatted(lastDay));
        account.warnOfInactivity(now);
        accounts.save(account);
    }
}
