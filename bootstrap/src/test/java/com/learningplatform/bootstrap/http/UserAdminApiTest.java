package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** User administration over HTTP (SRS 4.3: FR-008, FR-009). */
class UserAdminApiTest extends ApiTest {

    private String adminToken;

    @BeforeEach
    void signedInAdministrator() {
        adminToken = signIn(ADMIN);
    }

    @Test
    void theFirstAdministratorComesFromTheSetupConfiguration() { // A-12
        assertEquals("ADMINISTRATOR", http.get("/api/auth/session", adminToken).text("role"));
    }

    @Test
    void anAdministratorMakesAStudentAContentCreator() { // FR-009
        String token = signIn(registered());
        String userId = http.get("/api/auth/session", token).text("userId");

        Reply reply = http.put("/api/admin/users/" + userId + "/role", Map.of("role", "CONTENT_CREATOR"), adminToken);

        assertEquals(204, reply.status());
        assertEquals("CONTENT_CREATOR", http.get("/api/auth/session", token).text("role")); // at the next request
    }

    @Test
    void aSignedInStudentMayNotManageUsers() { // FR-009: signed in but not allowed is 403, not 401
        String token = signIn(registered());
        String userId = http.get("/api/auth/session", token).text("userId");

        Reply reply = http.put("/api/admin/users/" + userId + "/role", Map.of("role", "ADMINISTRATOR"), token);

        assertEquals(403, reply.status());
        assertEquals("STUDENT", http.get("/api/auth/session", token).text("role"));
    }

    @Test
    void administratorsSeeWhoAskedForTheirAccountToBeDeleted() { // FR-008, A-11
        String contact = registered();
        http.delete("/api/me", signIn(contact));

        Reply reply = http.get("/api/admin/deletion-requests", adminToken);

        assertEquals(200, reply.status());
        assertTrue(reply.list().stream().anyMatch(account -> contact.equals(account.get("contact"))
                && "DELETION_REQUESTED".equals(account.get("status"))), String.valueOf(reply.body()));
    }

    @Test
    void aStudentCannotSeeDeletionRequests() {
        assertEquals(403, http.get("/api/admin/deletion-requests", signIn(registered())).status());
    }

    @Test
    void anUnknownRoleIsABadRequestThatListsTheRoles() {
        String userId = http.get("/api/auth/session", signIn(registered())).text("userId");

        Reply reply = http.put("/api/admin/users/" + userId + "/role", Map.of("role", "HEADTEACHER"), adminToken);

        assertEquals(400, reply.status());
        assertEquals("Field 'role' must be one of STUDENT, CONTENT_CREATOR, ADMINISTRATOR", reply.text("detail"));
    }

    @Test
    void anUnknownUserIsNotFound() {
        Reply reply = http.put("/api/admin/users/" + UUID.randomUUID() + "/role", Map.of("role", "STUDENT"), adminToken);

        assertEquals(404, reply.status());
        assertTrue(reply.text("detail").startsWith("No user"), reply.text("detail"));
    }

    /** FR-009, SRS 14.1: administrators list every user, and open one. */
    @Test
    void administratorsListEveryUserAndOpenOne() {
        String contact = registered();
        String userId = http.get("/api/auth/session", signIn(contact)).text("userId");

        Reply all = http.get("/api/admin/users", adminToken);
        assertEquals(200, all.status());
        assertTrue(all.list().stream().anyMatch(user -> contact.equals(user.get("contact"))));
        Reply one = http.get("/api/admin/users/" + userId, adminToken);
        assertEquals(contact, one.text("contact"));
        assertEquals("STUDENT", one.text("role"));
    }

    @Test
    void studentsCannotListUsers() {
        assertEquals(403, http.get("/api/admin/users", signIn(registered())).status());
    }

    @Test
    void anUnknownUsersDetailsAreNotFound() {
        assertEquals(404, http.get("/api/admin/users/" + java.util.UUID.randomUUID(), adminToken).status());
    }
}
