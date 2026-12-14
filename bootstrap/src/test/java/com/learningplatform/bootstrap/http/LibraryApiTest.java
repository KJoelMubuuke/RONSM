package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A student's library over HTTP (SRS 6.7): resources saved for later (FR-016 lessons, FR-026 materials, FR-063 any
 * resource). Every test signs in a new student, so their saved list holds only what the test saved.
 */
class LibraryApiTest extends ContentApiTest {

    static final String SAVED = "/api/learning/saved";

    int save(String kind, String id, String token) {
        return http.put(SAVED + "/" + kind + "/" + id, null, token).status();
    }

    @Test
    void aStudentSavesALessonAndFindsItInTheirSavedList() {
        String title = unique("Quadratic equations");
        String lesson = published(lesson(title, "FREE"), "lessons");

        assertEquals(204, save("lessons", lesson, studentToken));

        Http.Reply saved = http.get(SAVED, studentToken);
        assertEquals(List.of(lesson), ids(saved));
        Map<String, Object> resource = saved.list().getFirst();
        assertEquals("LESSON", resource.get("type"));
        assertEquals(title, resource.get("title"));
        assertEquals(2520, ((Number) resource.get("durationSeconds")).intValue());
    }

    @Test
    void theMostRecentlySavedComesFirstAndSavingAgainChangesNothing() {
        String lesson = published(lesson(unique("Vectors"), "FREE"), "lessons");
        String paper = published(paper(unique("UCE Mathematics 2023")), "question-papers");

        assertEquals(204, save("lessons", lesson, studentToken));
        assertEquals(204, save("question-papers", paper, studentToken));
        assertEquals(204, save("lessons", lesson, studentToken));

        assertEquals(List.of(paper, lesson), ids(http.get(SAVED, studentToken)));
    }

    @Test
    void aResourceThatIsNotPublishedCannotBeSaved() {
        String draft = upload(lesson(unique("Draft lesson"), "FREE"));

        assertEquals(404, save("lessons", draft, studentToken));
        assertEquals(List.of(), ids(http.get(SAVED, studentToken)));
    }

    @Test
    void anUnknownKindOfResourceIsNotFound() {
        String lesson = published(lesson(unique("Waves"), "FREE"), "lessons");

        assertEquals(404, save("videos", lesson, studentToken));
    }

    @Test
    void aStudentRemovesWhatTheySaved() {
        String lesson = published(lesson(unique("Mole concept"), "FREE"), "lessons");
        String paper = published(paper(unique("UCE Chemistry 2023")), "question-papers");
        save("lessons", lesson, studentToken);
        save("question-papers", paper, studentToken);

        assertEquals(204, http.delete(SAVED + "/lessons/" + lesson, studentToken).status());

        assertEquals(List.of(paper), ids(http.get(SAVED, studentToken)));
    }

    @Test
    void removingSomethingThatWasNotSavedChangesNothing() {
        String lesson = published(lesson(unique("Titration"), "FREE"), "lessons");

        assertEquals(204, http.delete(SAVED + "/lessons/" + lesson, studentToken).status());
        assertEquals(List.of(), ids(http.get(SAVED, studentToken)));
    }

    @Test
    void theLibraryIsAStudentsOwn() {
        String lesson = published(lesson(unique("Optics"), "FREE"), "lessons");

        assertEquals(401, save("lessons", lesson, null));
        assertEquals(401, http.get(SAVED, null).status());
        assertEquals(403, save("lessons", lesson, adminToken));
        assertEquals(403, http.get(SAVED, adminToken).status());
        assertEquals(403, http.delete(SAVED + "/lessons/" + lesson, adminToken).status());
    }
}
