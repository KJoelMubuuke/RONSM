package com.learningplatform.accounts.application;

import com.learningplatform.accounts.domain.AccountStatus;
import com.learningplatform.curriculum.api.EducationLevelId;
import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import com.learningplatform.sharedkernel.NotFoundException;
import com.learningplatform.sharedkernel.Role;
import com.learningplatform.sharedkernel.UserId;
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

    @Nested
    class AccountDeletion {

        /** FR-008 + assumption A-11: every session ends, and signing in again within 30 days cancels the deletion. */
        @Test
        void requestingDeletionEndsSessionsAndSigningInAgainCancelsIt() {
            Actor student = signedInStudent();
            String token = fx.authentication.signIn("amina@example.com", PASSWORD).token();

            profiles.requestAccountDeletion(student);
            assertThrows(AccessDeniedException.class, () -> fx.authentication.authenticate(token));

            fx.authentication.signIn("amina@example.com", PASSWORD);
            assertEquals(AccountStatus.ACTIVE, fx.accounts.findById(student.userId()).orElseThrow().status());
        }

        /** FR-009, SRS 14.1: administrators see every user, sorted by contact, to manage them. */
        @Test
        void administratorsListEveryUser() {
            signedInStudent();
            Actor admin = signedInAdmin();

            assertEquals(List.of("admin@example.com", "amina@example.com"),
                    profiles.users(admin).stream().map(ProfileView::contact).toList());
        }

        @Test
        void onlyAdministratorsListUsers() {
            Actor student = signedInStudent();

            assertThrows(AccessDeniedException.class, () -> profiles.users(student));
        }

        @Test
        void administratorsSeePendingDeletionRequests() {
            Actor student = signedInStudent();
            Actor admin = signedInAdmin();

            profiles.requestAccountDeletion(student);

            List<ProfileView> pending = profiles.pendingDeletionRequests(admin);
            assertEquals(1, pending.size());
            assertEquals(AccountStatus.DELETION_REQUESTED, pending.getFirst().status());
        }
    }

    @Nested
    class Roles {

        /** FR-009, SRS 4.3: administrators manage users and roles. */
        @Test
        void anAdministratorCanMakeAUserAContentCreator() {
            Actor student = signedInStudent();
            Actor admin = signedInAdmin();

            profiles.assignRole(admin, student.userId(), Role.CONTENT_CREATOR);

            String token = fx.authentication.signIn("amina@example.com", PASSWORD).token();
            assertEquals(Role.CONTENT_CREATOR, fx.authentication.authenticate(token).role());
        }

        @Test
        void onlyAdministratorsCanAssignRoles() {
            Actor student = signedInStudent();

            assertThrows(AccessDeniedException.class,
                    () -> profiles.assignRole(student, student.userId(), Role.ADMINISTRATOR));
        }

        /** SRS 7.3: role changes are important administrative actions. */
        @Test
        void roleChangesAreAudited() {
            Actor student = signedInStudent();
            Actor admin = signedInAdmin();

            profiles.assignRole(admin, student.userId(), Role.CONTENT_CREATOR);

            assertEquals("ASSIGN_ROLE", fx.audit.getFirst().action());
        }
    }

    @Nested
    class Users {

        /** FR-009, SRS 14.1: an administrator looks a user up, for example the student who made a payment (FR-068). */
        @Test
        void anAdministratorReadsAnyUsersProfile() {
            Actor student = signedInStudent();
            Actor admin = signedInAdmin();

            ProfileView profile = profiles.profileOf(admin, student.userId());

            assertEquals("amina@example.com", profile.contact());
            assertEquals(Role.STUDENT, profile.role());
        }

        @Test
        void onlyAdministratorsReadOtherUsersProfiles() {
            Actor student = signedInStudent();
            Actor admin = signedInAdmin();

            assertThrows(AccessDeniedException.class, () -> profiles.profileOf(student, admin.userId()));
        }

        @Test
        void anUnknownUserIsNotFound() {
            Actor admin = signedInAdmin();

            assertThrows(NotFoundException.class, () -> profiles.profileOf(admin, UserId.generate()));
        }
    }
}
