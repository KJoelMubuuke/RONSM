package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.Platform;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base of the HTTP tests. Starts the whole system on a random port, as {@code java -jar} does, with a first
 * administrator and a fast password hash. Spring shares one running system between test classes, so every test
 * registers its own users with {@link #newContact()} instead of relying on a clean start.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "platform.setup.administrator.contact=" + ApiTest.ADMIN,
        "platform.setup.administrator.password=" + ApiTest.PASSWORD,
        "platform.security.password-hash-iterations=1000"})
abstract class ApiTest {

    static final String ADMIN = "admin@school.ug";
    static final String PASSWORD = "password-123";

    @Value("${local.server.port}")
    int port;

    @Autowired
    Platform platform;

    Http http;

    @BeforeEach
    void connect() {
        http = new Http(port);
    }

    /** An email address no other test uses. */
    static String newContact() {
        return "user-" + UUID.randomUUID() + "@school.ug";
    }

    /** Registers a new student through the API and returns their contact. */
    String registered() {
        String contact = newContact();
        assertEquals(201, http.post("/api/auth/register", Map.of("contact", contact, "password", PASSWORD)).status());
        return contact;
    }

    /** Signs in through the API and returns the session token. */
    String signIn(String contact) {
        return signIn(contact, PASSWORD);
    }

    String signIn(String contact, String password) {
        Http.Reply reply = http.post("/api/auth/sign-in", Map.of("contact", contact, "password", password));
        assertEquals(200, reply.status(), String.valueOf(reply.body()));
        return reply.text("token");
    }
}
