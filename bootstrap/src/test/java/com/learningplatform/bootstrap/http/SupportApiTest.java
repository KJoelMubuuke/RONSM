package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Help, support requests and feedback through the API (FR-052, FR-071, FR-072, SRS 14.1). */
class SupportApiTest extends ApiTest {

    private String studentToken;
    private String adminToken;

    @BeforeEach
    void signedIn() {
        studentToken = signIn(registered());
        adminToken = signIn(ADMIN);
    }

    private String submitted(String category, String message) {
        Reply reply = http.post("/api/support/requests", Map.of("category", category, "message", message), studentToken);
        assertEquals(201, reply.status(), String.valueOf(reply.body()));
        return reply.text("id");
    }

    @Test
    void aStudentAsksForHelpAndSeesTheirRequest() { // FR-071
        String id = submitted("PAYMENT_PROBLEM", "I paid but the guide is still locked.");

        Reply mine = http.get("/api/support/requests/mine", studentToken);
        assertEquals(200, mine.status());
        assertEquals(id, mine.list().getFirst().get("id"));
        assertEquals("OPEN", mine.list().getFirst().get("status"));
        assertEquals("PAYMENT_PROBLEM", http.get("/api/support/requests/" + id, studentToken).text("category"));
    }

    @Test
    void administratorsSeeTheOpenQueueAndResolveARequest() { // FR-072, SRS 14.1
        String id = submitted("FEEDBACK", "More chemistry lessons, please.");

        assertTrue(http.get("/api/support/requests", adminToken).list().stream().anyMatch(request -> id.equals(request.get("id"))));
        assertEquals(204, http.post("/api/support/requests/" + id + "/resolve", Map.of("note", "Thank you, noted."), adminToken).status());

        Reply resolved = http.get("/api/support/requests/" + id, studentToken);
        assertEquals("RESOLVED", resolved.text("status"));
        assertEquals("Thank you, noted.", resolved.text("resolution"));
        assertTrue(http.get("/api/support/requests", adminToken).list().stream().noneMatch(request -> id.equals(request.get("id"))));
    }

    @Test
    void studentsCannotSeeTheQueueNorOtherStudentsRequests() {
        String id = submitted("GENERAL", "How do I change my class?");
        String other = signIn(registered());

        assertEquals(403, http.get("/api/support/requests", studentToken).status());
        assertEquals(403, http.get("/api/support/requests/" + id, other).status());
        assertEquals(403, http.post("/api/support/requests/" + id + "/resolve", Map.of("note", "x"), studentToken).status());
    }

    @Test
    void aRequestNeedsAKnownCategoryAndAMessage() {
        assertEquals(400, http.post("/api/support/requests", Map.of("category", "SHOUTING", "message", "hi"), studentToken).status());
        assertEquals(400, http.post("/api/support/requests", Map.of("category", "GENERAL"), studentToken).status());
    }
}
