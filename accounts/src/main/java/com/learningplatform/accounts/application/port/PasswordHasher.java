package com.learningplatform.accounts.application.port;

import com.learningplatform.accounts.domain.PasswordHash;

/** Port: one-way password hashing (SRS 7.3). Implemented with PBKDF2 in infrastructure. */
public interface PasswordHasher {

    PasswordHash hash(String rawPassword);

    boolean matches(String rawPassword, PasswordHash hash);
}
