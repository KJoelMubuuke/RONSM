package com.learningplatform.accounts.application;

import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileServiceTest {

    private static final String PASSWORD = "correct-horse";

    private final AccountsFixture fx = new AccountsFixture();
    private final ProfileService profiles = fx.profiles;

    private Actor signedInStudent() {
        fx.authentication.register("amina@example.com", PASSWORD);
        return fx.authentication.authenticate(fx.authentication.signIn("amina@example.com", PASSWORD).token());
    }

    private Actor signedInAdmin() {
        fx.authentication.registerFirstAdministrator("admin@example.com", PASSWORD);
        return fx.authentication.authenticate(fx.authentication.signIn("admin@example.com", PASSWORD).token());
    }

    @Nested
    class Profile {

        /** FR-004. */
        @Test
        void aUserCanChangeTheirDisplayName() {
            Actor student = signedInStudent();

            profiles.changeDisplayName(student, "Amina K.");

            assertEquals("Amina K.", profiles.profileOf(student).displayName().orElseThrow());
        }

        /** FR-005: the level must be one the curriculum offers. */
        @Test
        void aStudentSelectsAnExistingEducationLevel() {
            Actor student = signedInStudent();
            EducationLevelId s4 = EducationLevelId.generate();
            fx.knownLevels.add(s4);

            profiles.selectEducationLevel(student, s4);

            assertEquals(s4, profiles.profileOf(student).educationLevel().orElseThrow());
        }

        @Test
        void anUnknownEducationLevelIsRejected() {
            Actor student = signedInStudent();

            assertThrows(NotFoundException.class, () -> profiles.selectEducationLevel(student, EducationLevelId.generate()));
        }

        /** FR-006. */
        @Test
        void aStudentSelectsPreferredSubjects() {
            Actor student = signedInStudent();
            SubjectId physics = SubjectId.generate();
            SubjectId biology = SubjectId.generate();
            fx.knownSubjects.addAll(Set.of(physics, biology));

            profiles.selectPreferredSubjects(student, Set.of(physics, biology));

            assertEquals(Set.of(physics, biology), profiles.profileOf(student).preferredSubjects());
        }

        @Test
        void oneUnknownSubjectRejectsTheWholeSelection() {
            Actor student = signedInStudent();
            SubjectId physics = SubjectId.generate();
            fx.knownSubjects.add(physics);

            assertThrows(NotFoundException.class,
                    () -> profiles.selectPreferredSubjects(student, Set.of(physics, SubjectId.generate())));
            assertTrue(profiles.profileOf(student).preferredSubjects().isEmpty());
        }
    }
}
