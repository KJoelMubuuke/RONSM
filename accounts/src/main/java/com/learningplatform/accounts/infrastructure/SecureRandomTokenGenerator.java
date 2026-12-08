package com.learningplatform.accounts.infrastructure;

import com.learningplatform.accounts.application.port.TokenGenerator;

import java.security.SecureRandom;
import java.util.Base64;

/** 256 random bits, URL-safe. Unguessable, so a session or reset code cannot be forged. */
public final class SecureRandomTokenGenerator implements TokenGenerator {

    private final SecureRandom random = new SecureRandom();

    @Override
    public String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
