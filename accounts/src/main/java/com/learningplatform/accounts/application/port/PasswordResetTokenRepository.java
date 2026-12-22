package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.PasswordResetToken;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository {

    void save(PasswordResetToken token);

    Optional<PasswordResetToken> findByCode(String code);

    /** A-49: how many of the account's codes expire after the moment, used or not. */
    int countExpiringAfter(UserId user, Instant moment);
}
