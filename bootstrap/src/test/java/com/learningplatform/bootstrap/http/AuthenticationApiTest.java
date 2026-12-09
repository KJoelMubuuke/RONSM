package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Registration, sign-in, sessions and password reset over HTTP (SRS 6.1: FR-001, FR-002, FR-003, FR-007). */
class AuthenticationApiTest extends ApiTest {

    @Nested
    class Registration {

        @Test
        void anyoneCanRegisterWithAContactAndAPassword() { // FR-001
            Reply reply = http.post("/api/auth/register", Map.of("contact", newContact(), "password", PASSWORD));

            assertEquals(201, reply.status());
            assertDoesNotThrow(() -> UUID.fromString(reply.text("userId")));
        }

        @Test
        void aContactCanHaveOnlyOneAccount() {
            String contact = registered();

            Reply second = http.post("/api/auth/register", Map.of("contact", contact, "password", PASSWORD));

            assertEquals(409, second.status());
            assertTrue(second.text("detail").contains(contact), second.text("detail"));
        }

        @Test
        void aShortPasswordIsRejected() { // A-07
            Reply reply = http.post("/api/auth/register", Map.of("contact", newContact(), "password", "short"));

            assertEquals(400, reply.status());
            assertTrue(reply.text("detail").contains("at least 8 characters"), reply.text("detail"));
        }

        @Test
        void aMissingFieldIsRejectedByName() {
            Reply reply = http.post("/api/auth/register", Map.of("contact", newContact()));

            assertEquals(400, reply.status());
            assertTrue(reply.text("detail").contains("password"), reply.text("detail"));
        }

        @Test
        void malformedJsonIsABadRequest() {
            assertEquals(400, http.postRaw("/api/auth/register", "{\"contact\": ").status());
        }

        @Test
        void everyErrorIsAProblemDetail() { // RFC 9457: one error format the apps can rely on
            Reply reply = http.post("/api/auth/register", Map.of("contact", newContact(), "password", "short"));

            assertTrue(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(reply.headers().getContentType()));
            assertEquals(400, ((Number) reply.json().get("status")).intValue());
            assertEquals("Bad Request", reply.text("title"));
        }
    }
}
