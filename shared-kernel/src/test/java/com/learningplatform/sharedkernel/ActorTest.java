package com.learningplatform.sharedkernel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** FR-009: role-based permissions for students, creators and administrators. */
class ActorTest {

    @Test
    void anActorHoldingOneOfTheAllowedRolesMayProceed() {
        Actor creator = new Actor(UserId.generate(), Role.CONTENT_CREATOR);

        assertDoesNotThrow(() -> creator.requireAnyOf(Role.ADMINISTRATOR, Role.CONTENT_CREATOR));
    }

    @Test
    void anActorWithoutAnAllowedRoleIsDenied() {
        Actor student = new Actor(UserId.generate(), Role.STUDENT);

        assertThrows(AccessDeniedException.class,
                () -> student.requireAnyOf(Role.ADMINISTRATOR, Role.CONTENT_CREATOR));
    }

    @Test
    void anActorMustHaveAnIdentityAndARole() {
        assertThrows(NullPointerException.class, () -> new Actor(null, Role.STUDENT));
        assertThrows(NullPointerException.class, () -> new Actor(UserId.generate(), null));
    }
}
