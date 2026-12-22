package com.learningplatform.bootstrap;

import com.learningplatform.accounts.application.port.MessageSender;
import com.learningplatform.accounts.domain.ContactIdentifier;
import com.learningplatform.accounts.domain.EmailAddress;
import com.learningplatform.accounts.domain.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Messages to users by email through Brevo (SRS 15, A-49), as its API documents it at developers.brevo.com:
 * {@code POST https://api.brevo.com/v3/smtp/email} with the {@code api-key} header, from a sender verified in Brevo.
 * Brevo's web API is used, not SMTP, because Render's free servers may not open SMTP connections.
 * <p>
 * An email leaves after the request is answered, on a thread of its own: the answer then takes as long whether or not
 * the contact has an account (A-10), and a slow or failing Brevo never breaks the request. A failure is logged,
 * without the message, which holds a reset code. There is no SMS service yet, so a phone number gets nothing.
 */
final class BrevoEmailSender implements MessageSender {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailSender.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SUBJECT = "Your RONSM account";

    /** One email to Brevo: {@code body} is the JSON it documents. */
    interface Transport {
        Reply send(String body);
    }

    record Reply(int status, String body) {
    }

    private final Transport transport;
    private final String senderEmail;
    private final String senderName;
    private final Executor background;

    BrevoEmailSender(Transport transport, String senderEmail, String senderName, Executor background) {
        this.transport = Objects.requireNonNull(transport);
        this.senderEmail = Objects.requireNonNull(senderEmail);
        this.senderName = Objects.requireNonNull(senderName);
        this.background = Objects.requireNonNull(background);
    }

    /** Brevo's servers, with the API key (xkeysib-…), sending one email at a time on a background thread. */
    static BrevoEmailSender connect(String apiKey, String senderEmail, String senderName) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        Transport transport = body -> {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(30))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            try {
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                return new Reply(response.statusCode(), response.body());
            } catch (IOException unreachable) {
                return new Reply(503, unreachable.getMessage());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return new Reply(503, "interrupted");
            }
        };
        Executor background = Executors.newSingleThreadExecutor(work -> {
            Thread thread = new Thread(work, "email");
            thread.setDaemon(true);
            return thread;
        });
        return new BrevoEmailSender(transport, senderEmail, senderName, background);
    }

    @Override
    public void send(ContactIdentifier to, String text) {
        switch (to) {
            case EmailAddress email -> background.execute(() -> deliver(email, text));
            case PhoneNumber ignored -> log.warn("A message to a phone number was not sent: there is no SMS service yet (A-49)");
        }
    }

    private void deliver(EmailAddress to, String text) {
        try {
            String body = JSON.writeValueAsString(Map.of(
                    "sender", Map.of("name", senderName, "email", senderEmail),
                    "to", List.of(Map.of("email", to.value())),
                    "subject", SUBJECT,
                    "textContent", text));
            Reply reply = transport.send(body);
            if (reply.status() != 201) {
                log.warn("Brevo did not send an email: status {}, {}", reply.status(), reply.body());
            }
        } catch (RuntimeException failure) {
            log.warn("Brevo did not send an email", failure);
        }
    }
}
