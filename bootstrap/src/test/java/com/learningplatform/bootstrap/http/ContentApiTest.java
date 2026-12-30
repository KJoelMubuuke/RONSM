package com.learningplatform.bootstrap.http;

import com.learningplatform.curriculum.api.SubjectId;
import com.learningplatform.sharedkernel.Actor;
import org.junit.jupiter.api.BeforeEach;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Base of the content HTTP tests (SRS 6.2 to 6.6, 6.10, 14.2): an administrator, a content creator, a student and
 * real curriculum ids, plus helpers that upload and publish through the API. Each test also gets a topic of its own. The running system is shared with the
 * other HTTP tests, so every resource gets a title no other test uses, and lists are checked for what they
 * contain rather than for their size.
 */
abstract class ContentApiTest extends ApiTest {

    String adminToken;
    String creatorToken;
    String studentToken;
    String levelId;
    String subjectId;
    String topicId;

    @BeforeEach
    void usersAndCurriculum() {
        adminToken = signIn(ADMIN);
        creatorToken = newCreator();
        studentToken = signIn(registered());
        levelId = platform.curriculum().educationLevels().getFirst().id().value().toString();
        SubjectId subject = platform.curriculum().subjects().getFirst().id();
        subjectId = subject.value().toString();
        // A lesson must sit under a topic (FR-011); the seeded curriculum has levels and subjects only.
        Actor admin = platform.authentication().authenticate(adminToken);
        topicId = platform.curriculum().createTopic(admin, subject, unique("Topic")).value().toString();
    }

    /** A newly registered user whom the administrator made a content creator (FR-009: it applies at once). */
    String newCreator() {
        String token = signIn(registered());
        String userId = http.get("/api/auth/session", token).text("userId");
        assertEquals(204, http.put("/api/admin/users/" + userId + "/role", Map.of("role", "CONTENT_CREATOR"),
                adminToken == null ? signIn(ADMIN) : adminToken).status());
        return token;
    }

    static String unique(String title) {
        return title + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    Map<String, Object> details(String title) {
        return Map.of("title", title, "description", "About " + title, "educationLevelId", levelId,
                "subjectId", subjectId, "topicId", topicId, "origin", "TEACHER_CREATED",
                "attribution", "St. Mary's College teachers");
    }

    Map<String, Object> lesson(String title, String accessLevel) {
        return Map.of("details", details(title), "accessLevel", accessLevel,
                "videoKey", "videos/" + UUID.randomUUID(), "durationSeconds", 2520);
    }

    Map<String, Object> material(String title, String accessLevel) {
        return Map.of("details", details(title), "accessLevel", accessLevel, "materialType", "NOTES", "file", file("PDF"));
    }

    Map<String, Object> paper(String title) {
        return Map.of("details", details(title), "examinationType", "PAST_PAPER", "year", 2023, "file", file("PDF"));
    }

    static Map<String, Object> file(String format) {
        return Map.of("storageKey", "documents/" + UUID.randomUUID(), "format", format, "sizeBytes", 120_000);
    }

    static Map<String, Object> money(long amount) {
        return Map.of("amount", amount, "currency", "UGX");
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> price(Http.Reply resource) {
        assertEquals(200, resource.status(), String.valueOf(resource.body()));
        return (Map<String, Object>) resource.json().get("price");
    }

    Map<String, Object> created(String path, Map<String, Object> body) {
        Http.Reply reply = http.post(path, body, creatorToken);
        assertEquals(201, reply.status(), String.valueOf(reply.body()));
        return reply.json();
    }

    String upload(Map<String, Object> lesson) {
        return created("/api/content/lessons", lesson).get("id").toString();
    }

    int step(String lessonId, String step, String token) {
        return http.post("/api/content/lessons/" + lessonId + "/" + step, null, token).status();
    }

    /** Submits, approves, confirms the rights of and publishes a resource (SRS 14.2, 16.1). */
    void publish(String kind, String id) {
        String base = "/api/content/" + kind + "/" + id + "/";
        assertEquals(204, http.post(base + "submit", null, creatorToken).status());
        for (String step : List.of("approve", "confirm-rights", "publish")) {
            Http.Reply reply = http.post(base + step, null, adminToken);
            assertEquals(204, reply.status(), step + ": " + reply.body());
        }
    }

    String published(Map<String, Object> body, String kind) {
        String id = created("/api/content/" + kind, body).get("id").toString();
        publish(kind, id);
        return id;
    }

    /** A published guide, priced as SRS 11.3 suggests, optionally for a paper and with a free preview. */
    String publishedGuide(String paperId, Map<String, Object> preview) {
        Map<String, Object> body = new HashMap<>(Map.of("details", details(unique("Solutions")), "file", file("PDF")));
        if (paperId != null) {
            body.put("questionPaperId", paperId);
        }
        if (preview != null) {
            body.put("preview", preview);
        }
        String id = created("/api/content/premium-guides", body).get("id").toString();
        assertEquals(204, http.put("/api/content/premium-guides/" + id + "/price", money(5000), adminToken).status());
        publish("premium-guides", id);
        return id;
    }

    static List<String> ids(Http.Reply list) {
        assertEquals(200, list.status(), String.valueOf(list.body()));
        return list.list().stream().map(resource -> resource.get("id").toString()).toList();
    }
}
