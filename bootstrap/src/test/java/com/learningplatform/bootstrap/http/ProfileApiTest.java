package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** "My Account" over HTTP (SRS 2.2, 6.1: FR-004, FR-005, FR-006, FR-008). */
class ProfileApiTest extends ApiTest {

    private String contact;
    private String token;

    @BeforeEach
    void signedInStudent() {
        contact = registered();
        token = signIn(contact);
    }

    @Test
    void aNewAccountShowsItsContactAndRoleAndNoChoicesYet() {
        Reply reply = http.get("/api/me", token);

        assertEquals(200, reply.status());
        assertEquals(contact, reply.text("contact"));
        assertEquals("STUDENT", reply.text("role"));
        assertEquals("ACTIVE", reply.text("status"));
        assertNull(reply.json().get("displayName"));
        assertNull(reply.json().get("educationLevelId"));
        assertEquals(List.of(), reply.json().get("preferredSubjectIds"));
    }

    @Test
    void theStudentChangesTheirDisplayName() { // FR-004
        assertEquals(204, http.put("/api/me/display-name", Map.of("displayName", "Amina"), token).status());

        assertEquals("Amina", http.get("/api/me", token).text("displayName"));
    }

    @Test
    void aBlankDisplayNameIsRejected() {
        assertEquals(400, http.put("/api/me/display-name", Map.of("displayName", "  "), token).status());
    }

    @Test
    void theStudentSelectsTheirClass() { // FR-005
        String s4 = levelId("S4");

        assertEquals(204, http.put("/api/me/education-level", Map.of("educationLevelId", s4), token).status());

        assertEquals(s4, http.get("/api/me", token).text("educationLevelId"));
    }

    @Test
    void onlyLevelsTheCurriculumOffersCanBeSelected() { // FR-005
        Reply reply = http.put("/api/me/education-level",
                Map.of("educationLevelId", UUID.randomUUID().toString()), token);

        assertEquals(404, reply.status());
        assertTrue(reply.text("detail").startsWith("No education level"), reply.text("detail"));
    }

    @Test
    void anIdThatIsNotAnIdIsABadRequest() {
        Reply reply = http.put("/api/me/education-level", Map.of("educationLevelId", "S4"), token);

        assertEquals(400, reply.status());
        assertEquals("Field 'educationLevelId' is not a valid id: S4", reply.text("detail"));
    }

    @Test
    void theStudentChoosesPreferredSubjects() { // FR-006
        List<String> chosen = List.of(subjectId("Physics"), subjectId("Biology"));

        assertEquals(204, http.put("/api/me/preferred-subjects", Map.of("subjectIds", chosen), token).status());

        List<?> saved = (List<?>) http.get("/api/me", token).json().get("preferredSubjectIds");
        assertEquals(Set.copyOf(chosen), Set.copyOf(saved));
    }

    @Test
    void askingToDeleteTheAccountEndsTheSessionAndSigningInAgainKeepsIt() { // FR-008, A-11
        assertEquals(202, http.delete("/api/me", token).status());
        assertEquals(401, http.get("/api/me", token).status());

        assertEquals(200, http.post("/api/auth/sign-in", Map.of("contact", contact, "password", PASSWORD)).status());
    }

    @Test
    void myAccountNeedsASession() {
        assertEquals(401, http.get("/api/me", null).status());
    }

    /** Ids of the curriculum seeded on first run (A-01, A-05). */
    private String levelId(String code) {
        return platform.curriculum().educationLevels().stream()
                .filter(level -> level.code().equals(code))
                .findFirst().orElseThrow()
                .id().value().toString();
    }

    private String subjectId(String name) {
        return platform.curriculum().subjects().stream()
                .filter(subject -> subject.name().equals(name))
                .findFirst().orElseThrow()
                .id().value().toString();
    }
}
