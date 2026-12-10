package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Opening, downloading and previewing through the API: the server-side premium check (FR-013, FR-025, FR-035, FR-043, FR-048). */
class ContentAccessApiTest extends ContentApiTest {


    @Test
    void aStudentOpensAFreeLessonByItsVideo() { // FR-013, SRS 9.3
        Map<String, Object> body = lesson(unique("Ohm's law"), "FREE");
        String id = published(body, "lessons");

        Http.Reply reply = http.post("/api/content/lessons/" + id + "/open", null, studentToken);

        assertEquals(200, reply.status());
        assertEquals(body.get("videoKey"), reply.text("storageKey"));
        assertEquals(false, reply.json().get("downloadAllowed"));
    }

    @Test
    void freeQuestionPapersDownloadButLessonsDoNot() { // FR-035, SRS 13.1, 13.2
        String paper = published(paper(unique("Physics Paper 2")), "question-papers");
        String lesson = published(lesson(unique("Streamed only"), "FREE"), "lessons");

        Http.Reply download = http.post("/api/content/question-papers/" + paper + "/download", null, studentToken);
        assertEquals(200, download.status());
        assertEquals(true, download.json().get("downloadAllowed"));
        assertEquals(403, http.post("/api/content/lessons/" + lesson + "/download", null, studentToken).status());
    }

    @Test
    void aGuidesFreePreviewNeedsNoPurchase() { // FR-043, SRS 11.1
        Map<String, Object> preview = file("PDF");
        String guide = publishedGuide(null, preview);

        Http.Reply reply = http.get("/api/content/premium-guides/" + guide + "/preview", studentToken);

        assertEquals(200, reply.status());
        assertEquals(preview.get("storageKey"), reply.text("storageKey"));
    }

    @Test
    void aGuideWithoutAPreviewHasNone() {
        String guide = publishedGuide(null, null);

        assertEquals(404, http.get("/api/content/premium-guides/" + guide + "/preview", studentToken).status());
    }
}
