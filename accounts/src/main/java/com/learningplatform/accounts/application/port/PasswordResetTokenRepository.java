package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.PasswordResetToken;

import java.util.Optional;

public interface PasswordResetTokenRepository {

    void save(PasswordResetToken token);

    Optional<PasswordResetToken> findByCode(String code);
}
