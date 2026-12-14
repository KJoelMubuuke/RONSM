package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The student's dashboard over HTTP (FR-062, SRS 6.7): "recent lessons, saved materials and purchased guides", in
 * one request. Every test signs in a new student, so the dashboard holds only what the test did.
 */
class DashboardApiTest extends ContentApiTest {

    static final String DASHBOARD = "/api/learning/dashboard";

    void open(String kind, String id) {
        assertEquals(200, http.post("/api/content/" + kind + "/" + id + "/open", null, studentToken).status());
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> part(Http.Reply dashboard, String name) {
        assertEquals(200, dashboard.status(), String.valueOf(dashboard.body()));
        return (List<Map<String, Object>>) dashboard.json().get(name);
    }

    @SuppressWarnings("unchecked")
    static List<String> recentIds(Http.Reply dashboard) {
        return part(dashboard, "recent").stream()
                .map(line -> ((Map<String, Object>) line.get("resource")).get("id").toString())
                .toList();
    }

    static List<String> ids(List<Map<String, Object>> resources) {
        return resources.stream().map(resource -> resource.get("id").toString()).toList();
    }

    @Test
    void theDashboardShowsWhatTheStudentOpenedSavedAndBought() {
        String lesson = published(lesson(unique("Kinematics"), "FREE"), "lessons");
        String paper = published(paper(unique("UCE Physics 2020")), "question-papers");
        open("lessons", lesson);
        assertEquals(204, http.put("/api/learning/saved/question-papers/" + paper, null, studentToken).status());

        Http.Reply dashboard = http.get(DASHBOARD, studentToken);

        assertEquals(List.of(lesson), recentIds(dashboard));
        assertEquals(false, part(dashboard, "recent").getFirst().get("completed"));
        assertEquals(List.of(paper), ids(part(dashboard, "saved")));
        assertEquals(List.of(), ids(part(dashboard, "purchased")));
    }

    @Test
    void theDashboardShowsTheFiveMostRecentlyOpened() { // A-30
        List<String> opened = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String lesson = published(lesson(unique("Lesson " + i), "FREE"), "lessons");
            open("lessons", lesson);
            opened.addFirst(lesson);
        }

        assertEquals(opened.subList(0, 5), recentIds(http.get(DASHBOARD, studentToken)));
    }

    @Test
    void theDashboardIsAStudentsOwn() {
        assertEquals(401, http.get(DASHBOARD, null).status());
        assertEquals(403, http.get(DASHBOARD, adminToken).status());
    }
}
