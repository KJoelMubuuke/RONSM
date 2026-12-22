package com.learningplatform.bootstrap.http;

import com.learningplatform.accounts.infrastructure.InMemoryMessageSender;
import com.learningplatform.accounts.infrastructure.InMemoryMessageSender.SentMessage;
import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Nested
    class SignInAndSessions {

        @Test
        void signingInGivesASessionToken() { // FR-002
            String contact = registered();

            Reply reply = http.post("/api/auth/sign-in", Map.of("contact", contact, "password", PASSWORD));

            assertEquals(200, reply.status());
            assertFalse(reply.text("token").isBlank());
            assertEquals("STUDENT", reply.text("role")); // A-12: self-registration always gives a student
            assertDoesNotThrow(() -> UUID.fromString(reply.text("userId")));
            assertDoesNotThrow(() -> Instant.parse(reply.text("expiresAt")));
        }

        @Test
        void theTokenIdentifiesTheUserOnLaterRequests() {
            String contact = registered();
            Reply signedIn = http.post("/api/auth/sign-in", Map.of("contact", contact, "password", PASSWORD));

            Reply session = http.get("/api/auth/session", signedIn.text("token"));

            assertEquals(200, session.status());
            assertEquals(signedIn.text("userId"), session.text("userId"));
            assertEquals("STUDENT", session.text("role"));
        }

        @Test
        void aWrongPasswordAndAnUnknownContactGetTheSameAnswer() { // FR-002: accounts cannot be discovered
            Reply wrongPassword = http.post("/api/auth/sign-in",
                    Map.of("contact", registered(), "password", "wrong-password"));
            Reply unknownContact = http.post("/api/auth/sign-in",
                    Map.of("contact", newContact(), "password", PASSWORD));

            assertEquals(401, wrongPassword.status());
            assertEquals(401, unknownContact.status());
            assertEquals(wrongPassword.text("detail"), unknownContact.text("detail"));
        }

        /**
         * SRS 7.3, A-47. The failures must outlast the refused requests, whose own changes are undone (one request,
         * one transaction).
         */
        @Test
        void afterTenWrongPasswordsSignInIsRefusedAndSaysHowLongToWait() {
            String contact = registered();
            for (int i = 1; i <= 10; i++) {
                assertEquals(401, http.post("/api/auth/sign-in", Map.of("contact", contact, "password", "wrong-password")).status(), "attempt " + i);
            }

            Reply refused = http.post("/api/auth/sign-in", Map.of("contact", contact, "password", PASSWORD));

            assertEquals(429, refused.status());
            assertTrue(refused.text("detail").contains("minutes"), refused.text("detail"));
            long wait = Long.parseLong(refused.headers().getFirst(HttpHeaders.RETRY_AFTER));
            assertTrue(wait > 0 && wait <= 900, "seconds to wait: " + wait);
            signIn(registered()); // everyone else signs in as before
        }

        @Test
        void aRequestWithoutATokenMustSignInFirst() {
            Reply reply = http.get("/api/auth/session", null);

            assertEquals(401, reply.status());
            assertEquals("Bearer", reply.headers().getFirst(HttpHeaders.WWW_AUTHENTICATE));
        }

        @Test
        void anUnknownTokenIsRejected() {
            assertEquals(401, http.get("/api/auth/session", "not-a-real-token").status());
        }

        @Test
        void signingOutEndsTheSession() { // FR-007
            String token = signIn(registered());

            assertEquals(204, http.post("/api/auth/sign-out", null, token).status());
            assertEquals(401, http.get("/api/auth/session", token).status());
        }
    }

    @Nested
    class PasswordReset {

        private static final String NEW_PASSWORD = "a-brand-new-password";

        @Test
        void askingForAResetLooksTheSameWhetherOrNotTheContactExists() { // A-10
            assertEquals(202, http.post("/api/auth/password-reset", Map.of("contact", registered())).status());
            assertEquals(202, http.post("/api/auth/password-reset", Map.of("contact", newContact())).status());
        }

        @Test
        void theCodeSentToTheUserSetsANewPassword() { // FR-003
            String contact = registered();
            http.post("/api/auth/password-reset", Map.of("contact", contact));

            Reply reply = http.post("/api/auth/password-reset/confirm",
                    Map.of("code", codeSentTo(contact), "newPassword", NEW_PASSWORD));

            assertEquals(204, reply.status());
            assertEquals(401, http.post("/api/auth/sign-in", Map.of("contact", contact, "password", PASSWORD)).status());
            signIn(contact, NEW_PASSWORD);
        }

        @Test
        void aNewPasswordEndsEveryExistingSession() { // FR-003
            String contact = registered();
            String oldToken = signIn(contact);
            http.post("/api/auth/password-reset", Map.of("contact", contact));

            http.post("/api/auth/password-reset/confirm", Map.of("code", codeSentTo(contact), "newPassword", NEW_PASSWORD));

            assertEquals(401, http.get("/api/auth/session", oldToken).status());
        }

        @Test
        void aWrongCodeIsRejected() {
            Reply reply = http.post("/api/auth/password-reset/confirm",
                    Map.of("code", "not-a-real-code", "newPassword", NEW_PASSWORD));

            assertEquals(401, reply.status());
        }

        /** Reads the code from the last message sent to the contact (the email/SMS stand-in, SRS 15). */
        private String codeSentTo(String contact) {
            SentMessage message = ((InMemoryMessageSender) platform.messages()).sent().stream()
                    .filter(sent -> sent.to().equals(contact))
                    .reduce((earlier, later) -> later)
                    .orElseThrow();
            String text = message.text();
            return text.substring("Your password reset code is ".length(), text.indexOf(". It expires"));
        }
    }

    /** SRS 7.3, 16.3, A-40: changing a password needs the current one, and ends every session. */
    @Test
    void aSignedInUserChangesTheirPassword() {
        String contact = registered();
        String token = signIn(contact);

        assertEquals(400, http.put("/api/auth/password", Map.of("currentPassword", "wrong-one-9", "newPassword", "new-password-1"), token).status());
        assertEquals(204, http.put("/api/auth/password", Map.of("currentPassword", PASSWORD, "newPassword", "new-password-1"), token).status());

        assertEquals(401, http.get("/api/auth/session", token).status());
        signIn(contact, "new-password-1");
    }
}
