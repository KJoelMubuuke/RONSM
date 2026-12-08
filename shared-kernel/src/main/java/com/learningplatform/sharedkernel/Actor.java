package com.learningplatform.sharedkernel;

import java.util.Arrays;
import java.util.Objects;

/**
 * The signed-in user performing a use case.
 * <p>
 * The outermost layer builds it after authenticating a session (Accounts' {@code authenticate}),
 * and passes it into every use case, so modules can check permissions without depending on Accounts.
 */
public record Actor(UserId userId, Role role) {

    public Actor {
        Objects.requireNonNull(userId, "Actor must have a user id");
        Objects.requireNonNull(role, "Actor must have a role");
    }

    public boolean has(Role candidate) {
        return role == candidate;
    }

    public boolean isAdministrator() {
        return role == Role.ADMINISTRATOR;
    }

    public void requireAnyOf(Role... allowed) {
        if (Arrays.stream(allowed).noneMatch(this::has)) {
            throw new AccessDeniedException(
                    "Role %s is not allowed here; requires one of %s".formatted(role, Arrays.toString(allowed)));
        }
    }
}
