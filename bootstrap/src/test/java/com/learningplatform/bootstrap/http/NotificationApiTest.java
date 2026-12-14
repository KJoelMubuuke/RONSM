package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The notification inbox, its preferences and announcements through the API (SRS 6.9). */
class NotificationApiTest extends ApiTest {

    private String studentToken;
    private String adminToken;

    private static String unique(String title) {
        return title + " " + UUID.randomUUID();
    }

    @BeforeEach
    void signedIn() {
        studentToken = signIn(registered());
        adminToken = signIn(ADMIN);
    }

    private Map<String, Object> announced(String title) {
        assertEquals(204, http.post("/api/admin/announcements", Map.of("title", title, "body", "Mock exams start on Monday."), adminToken).status());
        List<Map<String, Object>> inbox = http.get("/api/notifications", studentToken).list();
        return inbox.stream().filter(item -> title.equals(item.get("title"))).findFirst().orElseThrow();
    }

    @Test
    void anAnnouncementReachesEveryInboxUnread() { // SRS 6.9
        Map<String, Object> notice = announced(unique("Mock exams"));

        assertEquals("ANNOUNCEMENT", notice.get("category"));
        assertEquals(false, notice.get("read"));
        assertEquals(1, ((Number) http.get("/api/notifications/unread-count", studentToken).json().get("count")).intValue());
    }

    @Test
    void aNotificationIsMarkedReadOnlyByItsRecipient() {
        String id = (String) announced(unique("Holiday")).get("id");

        assertEquals(404, http.post("/api/notifications/" + id + "/read", null, signIn(registered())).status());
        assertEquals(204, http.post("/api/notifications/" + id + "/read", null, studentToken).status());
        assertEquals(0, ((Number) http.get("/api/notifications/unread-count", studentToken).json().get("count")).intValue());
    }

    @Test
    void newContentAlertsAreOptIn() { // SRS 6.9
        assertEquals(false, http.get("/api/notifications/preferences", studentToken).json().get("newContentAlerts"));

        assertEquals(204, http.put("/api/notifications/preferences", Map.of("newContentAlerts", true), studentToken).status());

        assertEquals(true, http.get("/api/notifications/preferences", studentToken).json().get("newContentAlerts"));
    }

    @Test
    void onlyAdministratorsAnnounce() {
        Reply reply = http.post("/api/admin/announcements", Map.of("title", "Hi", "body", "Hello"), studentToken);

        assertEquals(403, reply.status());
    }
}
