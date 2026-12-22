package com.learningplatform.bootstrap;

import com.learningplatform.accounts.domain.EmailAddress;
import com.learningplatform.accounts.domain.PhoneNumber;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Password-reset messages by email through Brevo (SRS 15, A-49), as its API documents it at developers.brevo.com:
 * {@code POST https://api.brevo.com/v3/smtp/email} with the {@code api-key} header answers 201 when the email is sent.
 */
class BrevoEmailSenderTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final List<String> sent = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private BrevoEmailSender.Reply reply = new BrevoEmailSender.Reply(201, "{\"messageId\":\"<1@relay>\"}");

    private final BrevoEmailSender brevo = new BrevoEmailSender(body -> {
        sent.add(body);
        return reply;
    }, "no-reply@ronsm.example", "RONSM", waiting::add);

    @Test
    void anEmailGoesFromTheVerifiedSenderAfterTheRequestHasBeenAnswered() {
        brevo.send(new EmailAddress("amina@example.com"), "Your password reset code is abc.");
        assertEquals(List.of(), sent, "not while the request waits, so its answer takes as long whether or not the account exists");

        waiting.forEach(Runnable::run);

        JsonNode email = JSON.readTree(sent.getFirst());
        assertEquals("no-reply@ronsm.example", email.path("sender").path("email").asString());
        assertEquals("RONSM", email.path("sender").path("name").asString());
        assertEquals("amina@example.com", email.path("to").get(0).path("email").asString());
        assertEquals("Your password reset code is abc.", email.path("textContent").asString());
        assertFalse(email.path("subject").asString("").isBlank());
    }

    @Test
    void aPhoneNumberIsNotEmailed() { // A-49: there is no SMS service yet
        brevo.send(new PhoneNumber("+256700000001"), "Your password reset code is abc.");
        waiting.forEach(Runnable::run);

        assertEquals(List.of(), sent);
    }

    @Test
    void aRefusalOrAnOutageIsLoggedAndNeverBreaksAnything() {
        brevo.send(new EmailAddress("amina@example.com"), "one");
        brevo.send(new EmailAddress("amina@example.com"), "two");
        reply = new BrevoEmailSender.Reply(400, "{\"code\":\"unauthorized\",\"message\":\"Key not found\"}");

        assertDoesNotThrow(() -> waiting.forEach(Runnable::run));
        assertEquals(2, sent.size());
    }
}
