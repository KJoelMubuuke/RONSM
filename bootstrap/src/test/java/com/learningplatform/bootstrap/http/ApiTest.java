package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.Platform;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base of the HTTP tests. Starts the whole system on a random port, as {@code java -jar} does, on its own
 * PostgreSQL database (Docker), with a first administrator and a fast password hash. Spring shares one running system between test classes, so every test
 * registers its own users with {@link #newContact()} instead of relying on a clean start.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "platform.setup.administrator.contact=" + ApiTest.ADMIN,
        "platform.setup.administrator.password=" + ApiTest.PASSWORD,
        "platform.security.password-hash-iterations=1000",
        "platform.payments.mode=test"})
abstract class ApiTest {

    static final String ADMIN = "admin@school.ug";
    static final String PASSWORD = "password-123";

    /**
     * Not the storage tests' database: those empty it between tests, which would remove the administrator the
     * running system created at start-up. Started once and shared by every HTTP test class.
     */
    private static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:16-alpine");

    static {
        DATABASE.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", DATABASE::getJdbcUrl);
        properties.add("spring.datasource.username", DATABASE::getUsername);
        properties.add("spring.datasource.password", DATABASE::getPassword);
    }

    /** A made-up store: the tests check the signed links the API gives, and never send a file. */
    static final String STORAGE = "https://storage.test/ronsm-test/";

    @DynamicPropertySource
    static void fileStorage(DynamicPropertyRegistry properties) {
        properties.add("platform.storage.endpoint", () -> "https://storage.test");
        properties.add("platform.storage.bucket", () -> "ronsm-test");
        properties.add("platform.storage.access.key", () -> "TESTACCESSKEY");
        properties.add("platform.storage.secret.key", () -> "test-secret-key");
    }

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
