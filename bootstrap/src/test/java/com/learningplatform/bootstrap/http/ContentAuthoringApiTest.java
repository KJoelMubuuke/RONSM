package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Uploading and editing content through the API (FR-018, FR-027, FR-037, FR-051, SRS 14.2). */
class ContentAuthoringApiTest extends ContentApiTest {


    @Test
    void aCreatorUploadsALessonAsADraft() { // FR-018, SRS 14.2
        String title = unique("Ohm's law");

        Http.Reply reply = http.post("/api/content/lessons", lesson(title, "FREE"), creatorToken);

        assertEquals(201, reply.status(), String.valueOf(reply.body()));
        Map<String, Object> lesson = reply.json();
        assertEquals("LESSON", lesson.get("type"));
        assertEquals(title, lesson.get("title"));
        assertEquals("DRAFT", lesson.get("status"));
        assertEquals("FREE", lesson.get("accessLevel"));
        assertEquals(2520, ((Number) lesson.get("durationSeconds")).intValue());
        assertEquals(levelId, lesson.get("educationLevelId"));
        assertEquals(subjectId, lesson.get("subjectId"));
        assertEquals("St. Mary's College teachers", lesson.get("source"));
        assertEquals("/api/content/lessons/" + lesson.get("id"), reply.headers().getLocation().getPath());
    }

    @Test
    void materialsPapersAndGuidesAreUploadedToo() { // FR-027, FR-037, FR-051, FR-039
        Map<String, Object> material = created("/api/content/materials", Map.of(
                "details", details(unique("Circuit symbols")), "accessLevel", "FREE",
                "materialType", "DIAGRAM", "file", file("PNG")));
        assertEquals("ACADEMIC_MATERIAL", material.get("type"));
        assertEquals("DIAGRAM", material.get("materialType"));
        assertEquals(true, material.get("downloadable"));

        Map<String, Object> paper = created("/api/content/question-papers", paper(unique("Physics Paper 1")));
        assertEquals("QUESTION_PAPER", paper.get("type"));
        assertEquals("PAST_PAPER", paper.get("examinationType"));
        assertEquals(2023, ((Number) paper.get("year")).intValue());

        Map<String, Object> guide = created("/api/content/premium-guides", Map.of(
                "details", details(unique("Physics Paper 1 solutions")), "questionPaperId", paper.get("id"),
                "file", file("PDF"), "preview", file("PDF")));
        assertEquals("PREMIUM_GUIDE", guide.get("type"));
        assertEquals("PREMIUM", guide.get("accessLevel"));
        assertEquals(paper.get("id"), guide.get("questionPaperId"));
        assertEquals(true, guide.get("previewAvailable"));
    }

    @Test
    void studentsCannotUpload() { // FR-018, SRS 4.2: creators and administrators upload
        assertEquals(403, http.post("/api/content/lessons", lesson(unique("Mine"), "FREE"), studentToken).status());
    }

    @Test
    void aMissingFieldIsABadRequestThatNamesIt() {
        Map<String, Object> noDetails = new HashMap<>(lesson(unique("x"), "FREE"));
        noDetails.remove("details");

        Http.Reply reply = http.post("/api/content/lessons", noDetails, creatorToken);

        assertEquals(400, reply.status());
        assertTrue(reply.text("detail").contains("'details'"), reply.text("detail"));
    }

    @Test
    void anUnknownChoiceIsABadRequestThatListsTheChoices() {
        Http.Reply reply = http.post("/api/content/lessons", lesson(unique("x"), "GOLD"), creatorToken);

        assertEquals(400, reply.status());
        assertTrue(reply.text("detail").contains("FREE, PREMIUM"), reply.text("detail"));
    }

    @Test
    void aSubjectOutsideTheCurriculumIsNotFound() { // SRS 14.2 step 29
        Map<String, Object> details = new HashMap<>(details(unique("x")));
        details.put("subjectId", UUID.randomUUID().toString());

        Http.Reply reply = http.post("/api/content/lessons", Map.of("details", details, "accessLevel", "FREE",
                "videoKey", "videos/x", "durationSeconds", 60), creatorToken);

        assertEquals(404, reply.status());
        // a 404 alone would also pass if the route were missing: the message proves the curriculum said no
        assertTrue(reply.text("detail").startsWith("No subject"), reply.text("detail"));
    }

    @Test
    void aCreatorEditsTheirDraftButNotSomeoneElses() { // FR-051, SRS 4.2-4.3
        String id = upload(lesson(unique("Draft"), "FREE"));
        String newTitle = unique("Better title");

        assertEquals(204, http.put("/api/content/lessons/" + id + "/details", details(newTitle), creatorToken).status());
        assertEquals(newTitle, http.get("/api/content/lessons/" + id, creatorToken).text("title"));
        assertEquals(403, http.put("/api/content/lessons/" + id + "/details", details("Not mine"), newCreator()).status());
    }

    @Test
    void aCreatorListsTheirOwnWorkInEveryStatus() {
        String id = upload(lesson(unique("Draft"), "FREE"));

        assertTrue(ids(http.get("/api/content/mine", creatorToken)).contains(id));
        assertFalse(ids(http.get("/api/content/mine", newCreator())).contains(id));
    }
}
