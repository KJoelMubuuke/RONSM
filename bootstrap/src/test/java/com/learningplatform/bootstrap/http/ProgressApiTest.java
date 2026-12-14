package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What a student opened and how far they got, over HTTP (SRS 6.7): the viewing history (FR-059, FR-060). Opening a
 * resource through Content records it (ResourceAccessed). Every test signs in a new student, so their history holds
 * only what the test opened.
 */
class ProgressApiTest extends ContentApiTest {

    static final String HISTORY = "/api/learning/history";

    void open(String kind, String id) {
        Http.Reply opened = http.post("/api/content/" + kind + "/" + id + "/open", null, studentToken);
        assertEquals(200, opened.status(), String.valueOf(opened.body()));
    }

    @SuppressWarnings("unchecked")
    static List<String> resourceIds(Http.Reply history) {
        assertEquals(200, history.status(), String.valueOf(history.body()));
        return history.list().stream()
                .map(item -> ((Map<String, Object>) item.get("resource")).get("id").toString())
                .toList();
    }

    @Test
    void aStudentSeesWhatTheyOpenedEachOnceAndTheLatestFirst() {
        String algebra = published(lesson(unique("Algebra"), "FREE"), "lessons");
        String paper = published(paper(unique("UCE Mathematics 2022")), "question-papers");

        open("lessons", algebra);
        open("question-papers", paper);
        open("lessons", algebra);

        assertEquals(List.of(algebra, paper), resourceIds(http.get(HISTORY, studentToken)));
    }

    @Test
    void eachLineSaysWhenItWasOpenedAndHowFarTheLessonGot() {
        String title = unique("Trigonometry");
        String lesson = published(lesson(title, "FREE"), "lessons");

        open("lessons", lesson);

        Map<String, Object> line = http.get(HISTORY, studentToken).list().getFirst();
        @SuppressWarnings("unchecked")
        Map<String, Object> resource = (Map<String, Object>) line.get("resource");
        assertEquals("LESSON", resource.get("type"));
        assertEquals(title, resource.get("title"));
        assertEquals(2520, ((Number) resource.get("durationSeconds")).intValue());
        assertNotNull(line.get("lastAccessedAt"));
        assertNull(line.get("resumeAtSeconds"));
        assertEquals(false, line.get("completed"));
    }

    @Test
    void aStudentWhoOpenedNothingHasAnEmptyHistory() {
        assertEquals(List.of(), resourceIds(http.get(HISTORY, studentToken)));
    }

    @Test
    void theHistoryIsAStudentsOwn() {
        assertEquals(401, http.get(HISTORY, null).status());
        assertEquals(403, http.get(HISTORY, adminToken).status());
    }
}
