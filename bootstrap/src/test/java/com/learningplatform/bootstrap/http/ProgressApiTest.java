package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What a student opened and how far they got, over HTTP (SRS 6.7): the viewing history (FR-059, FR-060), where a
 * lesson resumes (FR-014) and which lessons are completed (FR-061). Opening a resource through Content records it
 * (ResourceAccessed). Every test signs in a new student, so their history holds only what the test opened.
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

    String lessonPath(String lesson) {
        return "/api/learning/lessons/" + lesson;
    }

    int savePosition(String lesson, Object seconds, String token) {
        return http.put(lessonPath(lesson) + "/position", Map.of("positionSeconds", seconds), token).status();
    }

    @Test
    void aStudentResumesALessonWhereTheyStopped() { // FR-014
        String lesson = published(lesson(unique("Simultaneous equations"), "FREE"), "lessons");
        open("lessons", lesson);

        assertEquals(204, savePosition(lesson, 860, studentToken));

        Http.Reply progress = http.get(lessonPath(lesson) + "/progress", studentToken);
        assertEquals(200, progress.status(), String.valueOf(progress.body()));
        assertEquals(lesson, progress.text("lessonId"));
        assertEquals(860, ((Number) progress.json().get("positionSeconds")).intValue());
        assertEquals(false, progress.json().get("completed"));
        assertNull(progress.json().get("completedAt"));
        assertEquals(860, ((Number) http.get(HISTORY, studentToken).list().getFirst().get("resumeAtSeconds")).intValue());
    }

    @Test
    void anOpenedLessonWithNothingSavedStartsAtTheBeginning() { // FR-014
        String lesson = published(lesson(unique("Indices"), "FREE"), "lessons");
        open("lessons", lesson);

        Http.Reply progress = http.get(lessonPath(lesson) + "/progress", studentToken);

        assertEquals(200, progress.status(), String.valueOf(progress.body()));
        assertEquals(0, ((Number) progress.json().get("positionSeconds")).intValue());
        assertEquals(false, progress.json().get("completed"));
    }

    @Test
    void aPositionIsKeptOnlyForALessonTheStudentOpened() { // A-28
        String lesson = published(lesson(unique("Logarithms"), "FREE"), "lessons");

        assertEquals(409, savePosition(lesson, 60, studentToken));
    }

    @Test
    void aPositionMustBeWithinTheLesson() { // FR-014
        String lesson = published(lesson(unique("Matrices"), "FREE"), "lessons");
        open("lessons", lesson);

        assertEquals(400, savePosition(lesson, 2521, studentToken));
        assertEquals(400, savePosition(lesson, -1, studentToken));
        assertEquals(400, http.put(lessonPath(lesson) + "/position", Map.of(), studentToken).status());
        assertEquals(204, savePosition(lesson, 2520, studentToken));
    }

    @Test
    void anUnknownLessonIsNotFound() {
        String paper = published(paper(unique("UCE Physics 2021")), "question-papers");

        assertEquals(404, savePosition("5b0c9a2e-0000-4000-8000-000000000000", 60, studentToken));
        assertEquals(404, savePosition(paper, 60, studentToken));
    }

    int complete(String lesson, String token) {
        return http.post(lessonPath(lesson) + "/complete", null, token).status();
    }

    @Test
    void aStudentCompletesALessonAndTheHistoryShowsIt() { // FR-061
        String lesson = published(lesson(unique("Differentiation"), "FREE"), "lessons");
        open("lessons", lesson);

        assertEquals(204, complete(lesson, studentToken));

        Http.Reply progress = http.get(lessonPath(lesson) + "/progress", studentToken);
        assertEquals(true, progress.json().get("completed"));
        assertNotNull(progress.json().get("completedAt"));
        assertEquals(true, http.get(HISTORY, studentToken).list().getFirst().get("completed"));
    }

    @Test
    void aCompletedLessonStaysCompletedFromItsFirstCompletion() { // A-31
        String lesson = published(lesson(unique("Integration"), "FREE"), "lessons");
        open("lessons", lesson);
        complete(lesson, studentToken);
        Object first = http.get(lessonPath(lesson) + "/progress", studentToken).json().get("completedAt");

        assertEquals(204, savePosition(lesson, 120, studentToken));
        assertEquals(204, complete(lesson, studentToken));

        Http.Reply progress = http.get(lessonPath(lesson) + "/progress", studentToken);
        assertEquals(true, progress.json().get("completed"));
        assertEquals(first, progress.json().get("completedAt"));
        assertEquals(120, ((Number) progress.json().get("positionSeconds")).intValue());
    }

    @Test
    void onlyAnOpenedLessonCanBeCompleted() { // A-28
        String lesson = published(lesson(unique("Probability"), "FREE"), "lessons");

        assertEquals(409, complete(lesson, studentToken));
        assertEquals(404, complete("5b0c9a2e-0000-4000-8000-000000000000", studentToken));
    }

    @Test
    void historyAndProgressAreAStudentsOwn() {
        assertEquals(401, http.get(HISTORY, null).status());
        assertEquals(403, http.get(HISTORY, adminToken).status());
        String lesson = published(lesson(unique("Statistics"), "FREE"), "lessons");
        assertEquals(401, savePosition(lesson, 60, null));
        assertEquals(403, savePosition(lesson, 60, adminToken));
        assertEquals(403, http.get(lessonPath(lesson) + "/progress", adminToken).status());
        assertEquals(403, complete(lesson, adminToken));
    }
}
