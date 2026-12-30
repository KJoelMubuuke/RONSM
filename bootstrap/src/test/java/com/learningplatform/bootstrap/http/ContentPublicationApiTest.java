package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Review, publication, pricing and featuring through the API (SRS 6.10, 14.1, FR-019, FR-038, FR-049, FR-057). */
class ContentPublicationApiTest extends ContentApiTest {


    @Test
    void aLessonGoesFromDraftToPublishedAndStudentsFindIt() { // SRS 6.10, 14.2, FR-019, FR-038
        String title = unique("Projectile motion");
        String id = upload(lesson(title, "FREE"));

        assertEquals(204, step(id, "submit", creatorToken));
        assertTrue(ids(http.get("/api/content/review-queue", adminToken)).contains(id), "waits for review");
        assertEquals(204, step(id, "approve", adminToken));
        assertEquals(204, step(id, "confirm-rights", adminToken));
        assertEquals(204, step(id, "publish", adminToken));

        Http.Reply found = http.get("/api/content?type=LESSON&keyword=" + title, studentToken);
        assertEquals(List.of(id), ids(found));
        Map<String, Object> lesson = found.list().getFirst();
        assertEquals("PUBLISHED", lesson.get("status"));
        assertNotNull(lesson.get("publishedAt"));
    }

    @Test
    void unpublishedWorkIsInvisibleToStudents() {
        String title = unique("Secret draft");
        String id = upload(lesson(title, "FREE"));

        assertEquals(404, http.get("/api/content/lessons/" + id, studentToken).status());
        assertEquals(List.of(), ids(http.get("/api/content?keyword=" + title, studentToken)));
    }

    @Test
    void requestingChangesSendsTheWorkBackToItsCreator() { // FR-019
        String id = upload(lesson(unique("Needs work"), "FREE"));
        step(id, "submit", creatorToken);

        assertEquals(204, step(id, "request-changes", adminToken));

        assertEquals("DRAFT", http.get("/api/content/lessons/" + id, creatorToken).text("status"));
    }

    @Test
    void onlyAdministratorsApproveAndPublish() { // FR-019
        String id = upload(lesson(unique("Mine"), "FREE"));
        step(id, "submit", creatorToken);

        assertEquals(403, step(id, "approve", creatorToken));
        assertEquals(403, step(id, "publish", studentToken));
    }

    @Test
    void aStepThatTheStatusDoesNotAllowIsAConflict() {
        String id = upload(lesson(unique("Draft"), "FREE"));

        assertEquals(409, step(id, "publish", adminToken)); // a draft is not approved yet
    }

    @Test
    void publishingNeedsConfirmedDistributionRights() { // SRS 16.1
        String id = upload(lesson(unique("Rights unknown"), "FREE"));
        step(id, "submit", creatorToken);
        step(id, "approve", adminToken);

        assertEquals(409, step(id, "publish", adminToken));
    }

    @Test
    void archivedFreeWorkIsNoLongerOffered() {
        String id = published(lesson(unique("Old lesson"), "FREE"), "lessons");

        assertEquals(204, step(id, "archive", adminToken));

        assertEquals(404, http.get("/api/content/lessons/" + id, studentToken).status());
    }


    @Test
    void aPremiumMaterialShowsItsPriceButOpensOnlyAfterAPurchase() { // FR-042, FR-048, FR-049, FR-064
        String id = created("/api/content/materials", material(unique("Notes"), "PREMIUM")).get("id").toString();
        assertEquals(204, http.put("/api/content/materials/" + id + "/price", money(5000), adminToken).status());
        publish("materials", id);

        Map<String, Object> price = price(http.get("/api/content/materials/" + id, studentToken));
        assertEquals(5000, ((Number) price.get("amount")).intValue());
        assertEquals("UGX", price.get("currency"));
        assertEquals(403, http.post("/api/content/materials/" + id + "/open", null, studentToken).status());
    }

    @Test
    void aPremiumLessonIsPublishedWithoutAPriceAndCannotBeGivenOne() { // A-52
        String id = upload(lesson(unique("Masterclass"), "PREMIUM"));

        assertEquals(409, http.put("/api/content/lessons/" + id + "/price", money(5000), adminToken).status());
        publish("lessons", id);
        assertEquals(null, http.get("/api/content/lessons/" + id, studentToken).json().get("price"));
        assertEquals(403, http.post("/api/content/lessons/" + id + "/open", null, studentToken).status());
    }

    @Test
    void aNewGuideCostsTwoThousandShillings() { // A-53
        String id = created("/api/content/premium-guides",
                Map.of("details", details(unique("Solutions")), "file", file("PDF"))).get("id").toString();

        assertEquals(2000, ((Number) price(http.get("/api/content/premium-guides/" + id, creatorToken)).get("amount")).intValue());
    }

    @Test
    void onlyAdministratorsSetPrices() { // FR-049
        String id = created("/api/content/materials", material(unique("Notes"), "PREMIUM")).get("id").toString();

        assertEquals(403, http.put("/api/content/materials/" + id + "/price", money(5000), creatorToken).status());
    }

    @Test
    void aResourceIsMadeFreeOrPremium() { // FR-020, FR-028, FR-049
        String id = published(material(unique("Was free"), "FREE"), "materials");

        assertEquals(204, http.put("/api/content/materials/" + id + "/access",
                Map.of("accessLevel", "PREMIUM", "price", money(3000)), adminToken).status());
        assertEquals("PREMIUM", http.get("/api/content/materials/" + id, studentToken).text("accessLevel"));
        assertEquals(3000, ((Number) price(http.get("/api/content/materials/" + id, studentToken)).get("amount")).intValue());

        assertEquals(204, http.put("/api/content/materials/" + id + "/access", Map.of("accessLevel", "FREE"), adminToken).status());
        assertEquals(200, http.post("/api/content/materials/" + id + "/open", null, studentToken).status());
    }

    @Test
    void aLessonIsMadePremiumWithoutAPrice() { // A-52
        String id = published(lesson(unique("Was free"), "FREE"), "lessons");

        assertEquals(204, http.put("/api/content/lessons/" + id + "/access", Map.of("accessLevel", "PREMIUM"), adminToken).status());

        assertEquals("PREMIUM", http.get("/api/content/lessons/" + id, studentToken).text("accessLevel"));
    }

    @Test
    void makingAMaterialPremiumNeedsAPrice() { // FR-049
        String id = created("/api/content/materials", material(unique("x"), "FREE")).get("id").toString();

        Http.Reply reply = http.put("/api/content/materials/" + id + "/access", Map.of("accessLevel", "PREMIUM"), adminToken);

        assertEquals(400, reply.status());
        assertTrue(reply.text("detail").contains("price"), reply.text("detail"));
    }

    @Test
    void anUnknownCurrencyIsABadRequest() {
        String id = created("/api/content/materials", material(unique("x"), "PREMIUM")).get("id").toString();

        assertEquals(400, http.put("/api/content/materials/" + id + "/price",
                Map.of("amount", 5000, "currency", "XYZ"), adminToken).status());
    }

    @Test
    void everyPublicationStepIsAudited() { // SRS 7.3, 17.2
        String id = published(lesson(unique("Audited"), "FREE"), "lessons");

        List<String> actions = platform.audit().entries().stream()
                .filter(entry -> entry.target().equals("LESSON:" + id))
                .map(entry -> entry.action())
                .toList();

        assertEquals(List.of("SUBMIT_FOR_REVIEW", "APPROVE", "CONFIRM_RIGHTS", "PUBLISH"), actions);
    }

    @Test
    void administratorsListEveryResourceOfAKindInAnyStatus() { // SRS 6.10, 14.1
        String draft = upload(lesson(unique("Draft for the dashboard"), "FREE"));
        String submitted = upload(lesson(unique("Submitted for the dashboard"), "FREE"));
        step(submitted, "submit", creatorToken);

        Map<String, String> lessons = statuses(http.get("/api/content/manage?type=LESSON", adminToken));
        Map<String, String> drafts = statuses(http.get("/api/content/manage?type=LESSON&status=DRAFT", adminToken));

        assertEquals("DRAFT", lessons.get(draft));
        assertEquals("SUBMITTED_FOR_REVIEW", lessons.get(submitted));
        assertTrue(drafts.containsKey(draft));
        assertFalse(drafts.containsKey(submitted));
    }

    @Test
    void aManagedResourceShowsItsOriginAndWhetherItsRightsAreConfirmed() { // SRS 16.1, FR-038
        String id = upload(lesson(unique("Rights to check"), "FREE"));
        step(id, "submit", creatorToken);
        step(id, "approve", adminToken);

        Http.Reply before = http.get("/api/content/manage/lessons/" + id, adminToken);
        step(id, "confirm-rights", adminToken);
        Http.Reply after = http.get("/api/content/manage/lessons/" + id, adminToken);

        assertEquals(200, before.status(), String.valueOf(before.body()));
        assertEquals(id, resource(before.json()).get("id"));
        assertEquals("APPROVED", resource(before.json()).get("status"));
        assertEquals("TEACHER_CREATED", before.text("origin"));
        assertEquals("false", before.text("rightsConfirmed"));
        assertEquals("true", after.text("rightsConfirmed"));
    }

    @Test
    void onlyAdministratorsManageContent() { // SRS 4.3, 6.10
        String id = upload(lesson(unique("Not yours to manage"), "FREE"));

        assertEquals(403, http.get("/api/content/manage", creatorToken).status());
        assertEquals(403, http.get("/api/content/manage/lessons/" + id, creatorToken).status());
        assertEquals(404, http.get("/api/content/manage/lessons/" + java.util.UUID.randomUUID(), adminToken).status());
        assertEquals(400, http.get("/api/content/manage?status=LOST", adminToken).status());
    }

    /** Each managed resource's id and status. */
    private static Map<String, String> statuses(Http.Reply list) {
        assertEquals(200, list.status(), String.valueOf(list.body()));
        Map<String, String> statuses = new java.util.HashMap<>();
        for (Map<String, Object> managed : list.list()) {
            statuses.put(resource(managed).get("id").toString(), resource(managed).get("status").toString());
        }
        return statuses;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> resource(Map<String, Object> managed) {
        return (Map<String, Object>) managed.get("resource");
    }
}
