package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Lesson passes over HTTP (A-52), paid through the test provider (A-38). */
class LessonPassApiTest extends ContentApiTest {

    Http.Reply startPass(String plan, String token) {
        return http.post("/api/purchases", Map.of("kind", "lesson-passes", "id", plan, "method", "MOBILE_MONEY"), token);
    }

    Http.Reply passes(String token) {
        Http.Reply passes = http.get("/api/lesson-passes", token);
        assertEquals(200, passes.status(), String.valueOf(passes.body()));
        return passes;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> offers(Http.Reply passes) {
        return (List<Map<String, Object>>) passes.json().get("offers");
    }

    @SuppressWarnings("unchecked")
    static String amount(Map<String, Object> offer) {
        return String.valueOf(((Map<String, Object>) offer.get("price")).get("amount"));
    }

    int openLesson(String lesson) {
        return http.post("/api/content/lessons/" + lesson + "/open", null, studentToken).status();
    }

    @Test
    void thePassesOnSaleWithTheirDaysAndPrices() {
        Http.Reply passes = passes(studentToken);

        List<Map<String, Object>> offers = offers(passes);
        assertEquals(List.of("DAILY", "WEEKLY", "MONTHLY"), offers.stream().map(offer -> offer.get("plan")).toList());
        assertEquals(List.of(1, 7, 30), offers.stream().map(offer -> offer.get("days")).toList());
        assertEquals(List.of("1500", "8000", "25000"), offers.stream().map(LessonPassApiTest::amount).toList());
        assertNull(passes.json().get("activeUntil"));
    }

    @Test
    void aPaidPassOpensEveryPremiumLesson() {
        String lesson = published(lesson(unique("Vectors"), "PREMIUM"), "lessons");
        assertEquals(403, openLesson(lesson));

        Http.Reply started = startPass("WEEKLY", studentToken);
        assertEquals(201, started.status(), String.valueOf(started.body()));
        assertEquals("LESSON_PASS", started.text("type"));
        assertEquals("WEEKLY", started.text("resourceId"));
        assertEquals("Weekly lesson pass", started.text("title"));
        Http.Reply payment = http.post("/api/test-payments", Map.of("amount", money(8000)), studentToken);
        String reference = payment.text("reference");
        assertEquals(200, http.post("/api/purchases/" + started.text("id") + "/payment",
                Map.of("transactionReference", reference), studentToken).status());
        assertEquals(204, http.post("/api/test-payments/" + reference, Map.of("outcome", "SUCCEEDED"), studentToken).status());
        assertEquals("COMPLETED", http.post("/api/purchases/" + started.text("id") + "/check", null, studentToken).text("status"));

        assertEquals(200, openLesson(lesson));
        assertNotNull(passes(studentToken).text("activeUntil"));
    }

    @Test
    void aPremiumLessonIsNotSoldOnItsOwn() {
        String lesson = published(lesson(unique("Vectors"), "PREMIUM"), "lessons");

        Http.Reply refused = http.post("/api/purchases",
                Map.of("kind", "lessons", "id", lesson, "method", "MOBILE_MONEY"), studentToken);

        assertEquals(409, refused.status());
    }

    @Test
    void thereIsNoSuchPass() {
        assertEquals(404, startPass("YEARLY", studentToken).status());
    }

    @Test
    void anAdministratorSetsAPassPrice() {
        assertEquals(204, http.put("/api/admin/lesson-passes/WEEKLY/price", money(7000), adminToken).status());

        assertEquals("7000", amount(offers(passes(studentToken)).get(1)));
        assertEquals(403, http.put("/api/admin/lesson-passes/WEEKLY/price", money(1), studentToken).status());
        assertEquals(400, http.put("/api/admin/lesson-passes/WEEKLY/price", money(0), adminToken).status());
        assertEquals(404, http.put("/api/admin/lesson-passes/YEARLY/price", money(7000), adminToken).status());
    }
}
