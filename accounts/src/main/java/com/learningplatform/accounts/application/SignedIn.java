package com.learningplatform.accounts.application;

import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;

import java.time.Instant;

/** Result of a successful sign-in: the token the app sends with every later request. */
public record SignedIn(String token, UserId userId, Role role, Instant expiresAt) {
}
