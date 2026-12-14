package com.learningplatform.bootstrap.http;

import com.learningplatform.bootstrap.http.Http.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** The administrator's platform screens over HTTP: the audit log and sales reports (SRS 4.3, 14.1, 16). */
class PlatformAdminApiTest extends ApiTest {

    private String adminToken;
    private String studentToken;

    @BeforeEach
    void signedIn() {
        adminToken = signIn(ADMIN);
        studentToken = signIn(registered());
    }

    @Test
    void theAuditLogShowsTheNewestActionFirst() { // SRS 14.1, 16
        String title = "Audit " + System.nanoTime();
        assertEquals(204, http.post("/api/admin/announcements", Map.of("title", title, "body", "Hello"), adminToken).status());

        Reply log = http.get("/api/admin/audit-log", adminToken);
        assertEquals(200, log.status());
        Map<String, Object> newest = log.list().getFirst();
        assertEquals("ANNOUNCE", newest.get("action"));
        assertEquals(title, newest.get("target"));
        assertInstanceOf(String.class, newest.get("actor"));
        assertInstanceOf(String.class, newest.get("occurredAt"));
    }

    @Test
    void aSalesReportCoversTheDaysAskedFor() { // SRS 4.3, 14.1
        Reply report = http.get("/api/admin/sales-report?from=2020-01-01&to=2099-12-31", adminToken);
        assertEquals(200, report.status(), String.valueOf(report.body()));
        assertEquals("2020-01-01", report.text("from"));
        assertEquals("2099-12-31", report.text("to"));
        assertInstanceOf(List.class, report.json().get("lines"));
        assertInstanceOf(List.class, report.json().get("totals"));
    }

    @Test
    void aReportPeriodMustBeValid() {
        assertEquals(400, http.get("/api/admin/sales-report?from=2025-02-01&to=2025-01-01", adminToken).status());
        assertEquals(400, http.get("/api/admin/sales-report?from=yesterday&to=2025-01-01", adminToken).status());
    }

    @Test
    void onlyAdministratorsSeeThem() {
        assertEquals(403, http.get("/api/admin/audit-log", studentToken).status());
        assertEquals(403, http.get("/api/admin/sales-report?from=2025-01-01&to=2025-01-31", studentToken).status());
    }

    @Test
    void administratorsEditThePlatformSettings() { // A-42
        Reply settings = http.get("/api/admin/settings", adminToken);
        assertEquals(200, settings.status());
        assertEquals(true, settings.json().get("premiumGuideReviewRequired"));
        assertEquals(true, settings.json().get("questionPapersFree"));

        assertEquals(204, http.put("/api/admin/settings", Map.of("premiumGuideReviewRequired", false), adminToken).status());
        assertEquals(false, http.get("/api/admin/settings", adminToken).json().get("premiumGuideReviewRequired"));
        assertEquals(204, http.put("/api/admin/settings", Map.of("premiumGuideReviewRequired", true), adminToken).status());

        assertEquals(403, http.get("/api/admin/settings", studentToken).status());
        assertEquals(403, http.put("/api/admin/settings", Map.of("premiumGuideReviewRequired", false), studentToken).status());
    }
}
